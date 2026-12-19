package io.ontoaxis.object.repository.impl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.GraphEventDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

/**
 * 图投影的持久进度。领取与确认是独立的单条原子操作，网络请求期间不持有数据库锁。 令牌避免过期任务覆盖后来者的进度，重建只切换已经追平的代号。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqGraphProjectionRepository extends AbstractJooqRepository {

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 可缺省的数据库上下文
	 * @param resourceAuditService 管理操作审计
	 */
	public JooqGraphProjectionRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "GRAPH_STORAGE", "图投影进度暂不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 已认证的负责人
	 * @return 此范围的已提交进度，尚无对象时为空
	 */
	public GraphCheckpointDTO checkpoint(AuthenticatedIdentity actor) {
		return requireDslContext()
			.fetchOptional("select * from ont_graph_projection where issuer=? and subject=?", actor.issuer(),
					actor.subject())
			.map(this::mapGraphCheckpoint)
			.orElse(null);
	}

	/**
	 * @param actor 已授权的负责人
	 * @return 等待重建的进度
	 */
	public GraphCheckpointDTO rebuild(AuthenticatedIdentity actor) {
		var db = requireDslContext();
		// 旧代清理耗尽重试后，保留其代号并恢复清理。若新代正等待清理完成，沿用尚未写入的新代。
		var record = db.fetchOne(
				"""
						update ont_graph_projection set
						building=case when retired is not null and building is not null then building else gen_random_uuid() end,
						build_progress=0,attempts=0,retired=coalesce(retired,building),
						lease=null,ready_at=now(),updater_id=?,updater=?,update_time=now()
						where issuer=? and subject=? and (lease is null or ready_at<=now())
						and (retired is null or attempts>=8) and (building is null or attempts>0) returning *
						""",
				actor.subject(), actor.recordName(), actor.issuer(), actor.subject());
		if (record == null)
			throw new BusinessException(409, "GRAPH_BUSY", "无可重建的对象，或正在重建或清理，请稍后重试");
		var checkpoint = mapGraphCheckpoint(record);
		resourceAuditService.record(actor, "GRAPH_PROJECTION", checkpoint.id().toString(), "UPDATE");
		return checkpoint;
	}

	/**
	 * @return 单个可领取批次，不锁定其它负责人的进度
	 */
	public Optional<GraphCheckpointDTO> claim() {
		return requireDslContext().fetchOptional("""
				update ont_graph_projection set lease=gen_random_uuid(), ready_at=now()+interval '5 minutes'
				where id=(select id from ont_graph_projection where ready_at<=now() and attempts<8
				and (progress<head or building is not null or retired is not null)
				order by ready_at,id limit 1 for update skip locked) returning *
				""").map(this::mapGraphCheckpoint);
	}

	/**
	 * @param checkpoint 已领取的游标
	 * @param size 最多读取事件数
	 * @return 领取时已提交的连续事件
	 */
	public List<GraphEventDTO> events(GraphCheckpointDTO checkpoint, int size) {
		return requireDslContext()
			.fetch("""
					select position_no,entity_id,type_id,version,source_id,target_id,
					(extract(epoch from valid_from)*1000000)::bigint,(extract(epoch from valid_to)*1000000)::bigint
					,exists(select 1 from ont_object_event e where e.instance_id=g.entity_id and e.version=g.version and e.kind='DELETE')
					from ont_graph_event g where scope_id=? and position_no>? and position_no<=? order by position_no limit ?
					""",
					checkpoint.id(), checkpoint.cursor(), checkpoint.head(), size)
			.map(row -> new GraphEventDTO(row.get(0, Long.class), row.get(1, String.class), row.get(2, String.class),
					row.get(3, Long.class), row.get(4, String.class), row.get(5, String.class), row.get(6, Long.class),
					row.get(7, Long.class), row.get(8, Boolean.class)));
	}

	/**
	 * 只有完全追平的重建才替换在线代号。业务提交推进 head 时继续追赶。
	 * @param checkpoint 当前租约
	 * @param position 已在图库内提交的末尾位置
	 * @return 过期租约返回 false
	 */
	public boolean confirm(GraphCheckpointDTO checkpoint, long position) {
		return requireDslContext().execute("""
				update ont_graph_projection set
				retired=case when building is not null and head=? then generation else retired end,
				generation=case when building is not null and head=? then building else generation end,
				progress=case when building is null or head=? then ? else progress end,
				building=case when head=? then null else building end,
				build_progress=case when building is null or head=? then 0 else ? end,
				attempts=0,lease=null,ready_at=now(),confirmed_at=now(),updater_id=null,updater='系统',update_time=now()
				where id=? and lease=?
				""", position, position, position, position, position, position, position, checkpoint.id(),
				checkpoint.lease()) == 1;
	}

	/**
	 * @param checkpoint 领取旧代号的任务
	 * @param complete 已无多余投影节点时完成清理
	 */
	public void cleaned(GraphCheckpointDTO checkpoint, boolean complete) {
		requireDslContext().execute(
				"""
						update ont_graph_projection set retired=case when ? then null else retired end,
						lease=null,attempts=0,ready_at=now(),updater_id=null,updater='系统',update_time=now() where id=? and lease=?
						""",
				complete, checkpoint.id(), checkpoint.lease());
	}

	/**
	 * 指数退避。连续失败八次冻结该范围的投递，等待负责人显式重建。
	 * @param checkpoint 当前租约
	 */
	public void fail(GraphCheckpointDTO checkpoint) {
		requireDslContext().execute(
				"""
						update ont_graph_projection set attempts=attempts+1,lease=null,ready_at=now()+make_interval(secs=>power(2,attempts)),
						updater_id=null,updater='系统',update_time=now() where id=? and lease=?
						""",
				checkpoint.id(), checkpoint.lease());
	}

	/**
	 * @param row 单一负责人范围的进度记录
	 * @return 投影快照
	 */
	private GraphCheckpointDTO mapGraphCheckpoint(Record row) {
		var time = row.get("confirmed_at", OffsetDateTime.class);
		return new GraphCheckpointDTO(row.get("id", UUID.class), row.get("head", Long.class),
				row.get("generation", UUID.class), row.get("progress", Long.class), row.get("building", UUID.class),
				row.get("build_progress", Long.class), time == null ? null : time.toInstant(),
				row.get("attempts", Integer.class), row.get("lease", UUID.class), row.get("retired", UUID.class));
	}

}
