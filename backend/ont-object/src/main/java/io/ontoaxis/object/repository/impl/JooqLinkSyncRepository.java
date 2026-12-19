package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkStageDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 关联同步状态、分批暂存与超时恢复，运行号用于幂等重放。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLinkSyncRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SELECT = """
			 select id,type_id,release_no,status,preview,retry_of,matched,created,ended,issues::text as diagnostics,cursor_field,cursor_value,
			 create_time,finished_at,creator_id,creator,updater_id,updater,update_time from ont_link_sync_run where type_id=?
			""";

	/**
	 * 无数据库时仍支持契约生成。
	 * @param context 可缺省的事务数据库上下文
	 */
	public JooqLinkSyncRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LINK_UNAVAILABLE", "关联存储不可用"));
	}

	/**
	 * 运行历史在已校验负责人范围内分页。
	 * @param typeId 关联类型标识或空串
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 当前页与同范围总量
	 */
	public AccessPage<LinkSyncRunDTO> list(String typeId, int page, int size) {
		var db = requireDslContext();
		var key = parseUuid(typeId);
		long count = db.fetchSingle("select count(*) from ont_link_sync_run where type_id=?", key).get(0, Long.class);
		return new AccessPage<>(
				db.fetch(SELECT + " order by create_time desc,id limit ? offset ?", key, size, (page - 1) * size)
					.map(this::mapLinkSyncRun),
				count);
	}

	/**
	 * 限定类型避免同一请求号跨所有者重放。
	 * @param typeId 关联类型标识
	 * @param id 本次同步运行号
	 * @return 已有运行，不存在时为空
	 */
	public Optional<LinkSyncRunDTO> find(String typeId, String id) {
		return requireDslContext().fetchOptional(SELECT + " and id=? for update", parseUuid(typeId), parseUuid(id))
			.map(this::mapLinkSyncRun);
	}

	/**
	 * 先收回已过宽限期的遗留任务，过期回调须再次通过运行锁检查。
	 * @param typeId 关联类型标识
	 * @param timeout 包含恢复宽限期的最大秒数
	 * @return 已收回的遗留任务数
	 */
	public int recover(String typeId, long timeout) {
		var db = requireDslContext();
		var recovered = db.fetchOne("""
				 update ont_link_sync_run set status='FAILED',finished_at=now(),issues='["读取中断或超时，请重新同步"]',
				 updater_id=null,updater='系统',update_time=now() where type_id=? and status='RUNNING'
				 and create_time<now()-make_interval(secs=>?) returning id
				""", parseUuid(typeId), timeout);
		if (recovered == null)
			return 0;
		db.execute("delete from ont_link_sync_stage where run_id=?", recovered.get(0, UUID.class));
		return 1;
	}

	/**
	 * 先定位同版本最后一次真实提交，再比较列名。全量同步或切换列后不允许回退到更早的同名游标。
	 * @param typeId 已锁定的关联类型
	 * @param release 当前固定版本
	 * @param cursorField 本次递增列
	 * @return 本次读取下界，无可复用进度时为空串
	 */
	public String lowerBound(String typeId, long release, String cursorField) {
		return requireDslContext().fetchOptional("""
				select cursor_field,cursor_value from ont_link_sync_run
				where type_id=? and release_no=? and status='SUCCEEDED' and not preview
				order by finished_at desc,id limit 1
				""", parseUuid(typeId), release)
			.filter(row -> cursorField.equals(row.get("cursor_field", String.class)))
			.map(row -> row.get("cursor_value", String.class))
			.orElse("");
	}

	/**
	 * 每个类型只能有一个未终止的运行。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识
	 * @param release 固定的关联类型版本
	 * @param id 本次同步运行号
	 * @param preview 仅试算差异，不写入事实
	 * @param readId 数据集内部读取标识
	 * @param retryOf 原失败运行号，首次运行为空串
	 * @param cursorField 递增列名，空串为全量
	 * @param lowerBound 当前读取下界
	 */
	public void start(AuthenticatedIdentity actor, String typeId, long release, String id, boolean preview,
			String readId, String retryOf, String cursorField, String lowerBound) {
		if (requireDslContext().execute(
				"""
						insert into ont_link_sync_run(id,type_id,release_no,read_id,preview,status,creator_id,creator,updater_id,updater,retry_of,cursor_field,cursor_lower_bound)
						values(?,?,?,?,?,'RUNNING',?,?,?,?,?,?,?) on conflict do nothing
						""",
				parseUuid(id), parseUuid(typeId), release, parseUuid(readId), preview, actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName(), retryOf.isEmpty() ? null : parseUuid(retryOf),
				cursorField, lowerBound) != 1)
			throw new BusinessException(409, "LINK_SYNC_ACTIVE", "该类型正在同步或请求号已使用");
	}

	/**
	 * 保留原行序号，跨批重复关系在完整读取后统一检查。
	 * @param actor 可信入口解析的负责人
	 * @param id 本次同步运行号
	 * @param rows 当前批的已转换关联行
	 * @param offset 此前累计的行数
	 */
	public void stage(AuthenticatedIdentity actor, String id, List<LinkStageDTO> rows, int offset) {
		requireDslContext().execute("""
				insert into ont_link_sync_stage(run_id,ordinal,source_key,target_key,properties,creator_id,creator)
				select ?,cast(? as integer)+seq,value->>'source',value->>'target',value->'attributes',?,?
				from jsonb_array_elements(cast(? as jsonb)) with ordinality stage(value,seq)
				""", parseUuid(id), offset, actor.subject(), actor.recordName(), JSON.writeValueAsString(rows));
	}

	/**
	 * 只有领取的活动任务可以写入最终状态，结束时删除全部暂存。
	 * @param actor 可信入口解析的负责人
	 * @param run 已验证归属的同步运行
	 * @param matched 通过校验的关系数量
	 * @param created 新建有效区间数量
	 * @param ended 关闭有效区间数量
	 * @param issues 空列表表示成功，否则为诊断明细
	 * @param candidate 本次完整读取的候选游标
	 * @return 记录最终状态后的运行
	 */
	public LinkSyncRunDTO finish(AuthenticatedIdentity actor, LinkSyncRunDTO run, int matched, int created, int ended,
			List<String> issues, String candidate) {
		var db = requireDslContext();
		UUID key = parseUuid(run.id());
		String committed = issues.isEmpty() && !run.preview() && !run.cursorField().isEmpty() ? candidate : "";
		if (db.execute(
				"""
						update ont_link_sync_run set matched=?,created=?,ended=?,status=?,issues=cast(? as jsonb),finished_at=clock_timestamp(),
						 cursor_value=?,updater_id=?,updater=?,update_time=clock_timestamp() where id=? and status='RUNNING'
						""",
				matched, created, ended, issues.isEmpty() ? "SUCCEEDED" : "FAILED", JSON.writeValueAsString(issues),
				committed, actor.subject(), actor.recordName(), key) != 1)
			throw new BusinessException(409, "LINK_SYNC_ENDED", "运行已结束");
		db.execute("delete from ont_link_sync_stage where run_id=?", key);
		return find(run.typeId(), run.id()).orElseThrow();
	}

	/**
	 * 读取固定列投影，还原当前定义或运行状态。
	 * @param row 已校验范围的查询结果
	 * @return 当前投影的业务数据
	 */
	private LinkSyncRunDTO mapLinkSyncRun(Record row) {
		OffsetDateTime finished = row.get("finished_at", OffsetDateTime.class);
		return new LinkSyncRunDTO(row.get("id", String.class), row.get("type_id", String.class),
				row.get("release_no", Long.class), row.get("status", String.class), row.get("preview", Boolean.class),
				row.get("retry_of") == null ? "" : row.get("retry_of", String.class), row.get("matched", Integer.class),
				row.get("created", Integer.class), row.get("ended", Integer.class),
				List.of(JSON.readValue(row.get("diagnostics", String.class), String[].class)),
				row.get("create_time", OffsetDateTime.class).toInstant(),
				finished == null ? null : finished.toInstant(), row.get("cursor_field", String.class),
				row.get("cursor_value", String.class), recordAudit(row));
	}

}
