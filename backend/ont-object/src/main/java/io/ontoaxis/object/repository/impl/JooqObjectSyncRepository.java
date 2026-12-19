package io.ontoaxis.object.repository.impl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 同步运行、隔离暂存和对象变更的 PostgreSQL 仓储。上层先核验类型归属，所有运行查询再按类型限定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectSyncRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String RUN = """
			select id,read_id,type_id,release_no,dataset_id,revision,preview,retry_of,status,started_at,
			       finished_at,created,updated,unchanged,missing,cursor_field,cursor_value,issues::text,
			       creator_id,creator,create_time,updater_id,updater,update_time
			from ont_object_sync_run where type_id=?
			""";

	private final DataReadProperties dataReadProperties;

	/**
	 * 与其他对象仓储使用同一个事务感知连接。
	 * @param dslContext 可选数据库上下文，未配置时禁止业务读写
	 * @param dataReadProperties 读取超时，用于计算中断回收时点
	 */
	public JooqObjectSyncRepository(Optional<DSLContext> dslContext, DataReadProperties dataReadProperties) {
		super(dslContext, () -> new BusinessException(503, "OBJECT_SYNC_UNAVAILABLE", "同步存储不可用"));
		this.dataReadProperties = dataReadProperties;
	}

	/**
	 * 在已校验归属的类型内分页读取。
	 * @param typeId 对象类型标识
	 * @param page 从一开始的页码
	 * @param size 单页记录数
	 * @return 记录及同范围总数
	 */
	public AccessPage<ObjectSyncRunDTO> list(String typeId, int page, int size) {
		DSLContext db = requireDslContext();
		UUID type = parseUuid(typeId);
		long count = db.fetchSingle("select count(*) from ont_object_sync_run where type_id=?", type)
			.get(0, Long.class);
		return new AccessPage<>(
				db.fetch(RUN + " order by started_at desc,id limit ? offset ?", type, size, (long) (page - 1) * size)
					.map(this::mapObjectSyncRun),
				count);
	}

	/**
	 * 仅允许同一类型重放已知请求或检查重试来源。
	 * @param typeId 对象类型标识
	 * @param id 同步运行标识
	 * @return 找不到本类型的运行时为空
	 */
	public Optional<ObjectSyncRunDTO> find(String typeId, String id) {
		return requireDslContext().fetchOptional(RUN + " and id=?", parseUuid(typeId), parseUuid(id))
			.map(this::mapObjectSyncRun);
	}

	/**
	 * 唯一约束保证同一类型不会出现两个活动任务，取消和提交线性化在运行行锁上。
	 * @param typeId 对象类型标识
	 * @param id 同步运行标识
	 * @return 持锁运行记录
	 * @throws BusinessException 运行不存在或不属于该类型
	 */
	public ObjectSyncRunDTO lock(String typeId, String id) {
		return requireDslContext().fetchOptional(RUN + " and id=? for update", parseUuid(typeId), parseUuid(id))
			.map(this::mapObjectSyncRun)
			.orElseThrow(() -> new BusinessException(404, "SYNC_MISSING", "同步记录不存在"));
	}

	/**
	 * 运行记录保留执行人与来源读取号。
	 * @param row 运行查询结果
	 * @return 合并审计信息的运行摘要
	 */
	private ObjectSyncRunDTO mapObjectSyncRun(Record row) {
		OffsetDateTime finish = row.get("finished_at", OffsetDateTime.class);
		return new ObjectSyncRunDTO(row.get("id", String.class), row.get("read_id", String.class),
				row.get("type_id", String.class), row.get("release_no", Long.class),
				row.get("dataset_id", String.class), row.get("revision", Long.class), row.get("preview", Boolean.class),
				row.get("retry_of") == null ? "" : row.get("retry_of", String.class), row.get("status", String.class),
				row.get("started_at", OffsetDateTime.class).toInstant(), finish == null ? null : finish.toInstant(),
				row.get("created", Integer.class), row.get("updated", Integer.class),
				row.get("unchanged", Integer.class), row.get("missing", Integer.class),
				row.get("cursor_field", String.class), row.get("cursor_value", String.class),
				List.of(JSON.readValue(row.get("issues", String.class), String[].class)), recordAudit(row));
	}

	/**
	 * 只与最近一次正式提交比较。若中间执行过全量、换列或更换映射，不能回退复用更早的边界。
	 * @param typeId 已锁定的对象类型
	 * @param release 类型发布版本
	 * @param definition 固定的数据集及映射
	 * @param cursorField 本次增量字段
	 * @return 同范围的最近提交值，无可用进度时为空串
	 */
	public String lowerBound(String typeId, long release, ObjectTypeDefinitionDTO definition, String cursorField) {
		return requireDslContext().fetchOptional("""
				select case when release_no=? and dataset_id=? and revision=? and cursor_field=?
				    then cursor_value else '' end
				from ont_object_sync_run where type_id=? and status='SUCCEEDED' and not preview
				order by finished_at desc,id limit 1
				""", release, parseUuid(definition.datasetId()), definition.revision(), cursorField, parseUuid(typeId))
			.map(row -> row.get(0, String.class))
			.orElse("");
	}

	/**
	 * 分配内部读取号，避免与调用者自行发起的数据集预览或导出混淆。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param release 当前映射发布版本
	 * @param definition 固定版本的映射定义
	 * @param runId 同步运行标识
	 * @param preview 是否仅计算差异
	 * @param retryOf 同版本原运行号，首次为空串
	 * @param cursorField 增量读取列，全量为空串
	 * @throws BusinessException 已有其他任务或运行标识冲突
	 */
	public void start(AuthenticatedIdentity actor, String typeId, long release, ObjectTypeDefinitionDTO definition,
			String runId, boolean preview, String retryOf, String cursorField) {
		int started = requireDslContext().execute("""
				insert into ont_object_sync_run(id,read_id,type_id,release_no,dataset_id,revision,preview,retry_of,
				    cursor_field,status,creator_id,creator,updater_id,updater)
				values (?,?,?,?,?,?,?,?,?,'RUNNING',?,?,?,?) on conflict do nothing
				""", parseUuid(runId), UUID.randomUUID(), parseUuid(typeId), release, parseUuid(definition.datasetId()),
				definition.revision(), preview, retryOf.isEmpty() ? null : parseUuid(retryOf), cursorField,
				actor.subject(), actor.recordName(), actor.subject(), actor.recordName());
		if (started != 1)
			throw new BusinessException(409, "SYNC_CONFLICT", "类型正在同步或请求号已使用，请先检查同步记录");
	}

	/**
	 * 分批写入暂存，跨批主键重复由唯一索引拦截，无需在内存维护全量键集合。
	 * @param actor 已授权的类型负责人
	 * @param id 同步运行标识
	 * @param key 业务键属性编码
	 * @param rows 当前批次的规范化对象属性
	 * @param offset 前序已暂存行数
	 * @throws BusinessException 同批或跨批业务键重复
	 */
	public void stage(AuthenticatedIdentity actor, String id, String key, List<Map<String, String>> rows, int offset) {
		int inserted = requireDslContext().execute("""
				insert into ont_object_sync_stage(run_id,business_key,properties,creator_id,creator)
				select ?,value->>cast(? as text),value,?,? from jsonb_array_elements(cast(? as jsonb))
				on conflict do nothing
				""", parseUuid(id), key, actor.subject(), actor.recordName(), JSON.writeValueAsString(rows));
		if (inserted != rows.size())
			throw new BusinessException(422, "SYNC_DUPLICATE_KEY",
					"第 " + (offset + 1) + " 至 " + (offset + rows.size()) + " 行存在重复主键 " + key);
	}

	/**
	 * 在同一快照比较、写入并追加事件。非数据集字段优先保留原值，仅新增实例使用默认值。
	 * 未匹配到来源行时，仅同数据集同版本的完整同步可标记待删除。预览共用差异计算但关闭写入。
	 * @param actor 执行人
	 * @param run 已加锁的活动运行
	 * @param definition 已固定的映射
	 * @param expected 数据集确认的完整行数
	 */
	public void publish(AuthenticatedIdentity actor, ObjectSyncRunDTO run, ObjectTypeDefinitionDTO definition,
			int expected) {
		List<String> sourceFields = definition.properties()
			.stream()
			.filter(p -> "DATASET".equals(p.source()))
			.map(p -> p.code())
			.toList();
		UUID id = parseUuid(run.id());
		UUID type = parseUuid(run.typeId());
		// 人工删除是明确的业务决定。来源仍含同键时要求解决冲突，不能按“缺失后恢复”处理。
		if (requireDslContext().fetchSingle("""
				select exists(select 1 from ont_object_sync_stage s join ont_object_instance i
				  on i.type_id=? and i.business_key=s.business_key
				  where s.run_id=? and (i.deleted_at is not null or i.baseline_run_id is null))
				""", type, id).get(0, Boolean.class))
			throw new BusinessException(409, "SYNC_ACTION_CONFLICT", "来源主键与人工创建或删除的对象冲突，请核对来源后重试");
		Record result = requireDslContext().fetchSingle(
				"""
						with source_keys as (
						  select array(select jsonb_array_elements_text(cast(? as jsonb))) as keys
						), existing as (
						  select i.id,i.business_key,i.properties,i.title,i.version,i.deletion_candidate,
						         r.dataset_id=? and r.revision=? as same_scope
						  from ont_object_instance i join ont_object_sync_run r on r.id=i.baseline_run_id where i.type_id=? and i.deleted_at is null
						), incoming as (
						  select business_key,properties from ont_object_sync_stage where run_id=?
						), combined as (
						  select coalesce(e.id,gen_random_uuid()) as id,coalesce(e.business_key,s.business_key) as business_key,
						         coalesce(e.version,0)+1 as version,e.properties as prior,e.title as prior_title,
						         e.deletion_candidate as was_missing,s.business_key is null as absent,e.same_scope,
						         case when s.business_key is null then e.properties
						              else s.properties || coalesce(e.properties - k.keys,'{}'::jsonb) end as properties
						  from existing e full join incoming s using (business_key) cross join source_keys k
						  where s.business_key is not null or (? and not e.deletion_candidate and e.same_scope)
						), titled as (
						  select c.*,coalesce(nullif(properties->>cast(? as text),''),business_key) as title from combined c
						), differences as (
						  select t.*,case when absent then 'MISSING' when version=1 then 'CREATE'
						    when was_missing then 'RESTORE' when properties<>prior or title<>prior_title then 'UPDATE'
						    else 'UNCHANGED' end as kind from titled t
						), rebase as (
						  update ont_object_instance i set baseline_run_id=?
						  from differences d where not ? and d.kind='UNCHANGED' and not d.same_scope
						    and i.id=d.id and i.version=d.version-1 returning i.id
						), changed as (
						  insert into ont_object_instance(id,type_id,business_key,title,properties,version,run_id,release_no,
						          baseline_run_id,deletion_candidate,creator_id,creator,updater_id,updater)
						  select id,?,business_key,title,properties,version,?,?,?,absent,?,?,?,? from differences
						  where not ? and kind<>'UNCHANGED'
						  on conflict (id) do update set title=excluded.title,properties=excluded.properties,
						    version=excluded.version,run_id=excluded.run_id,release_no=excluded.release_no,
						    baseline_run_id=excluded.baseline_run_id,
						    deletion_candidate=excluded.deletion_candidate,updater_id=excluded.updater_id,
						    updater=excluded.updater,update_time=now()
						  where ont_object_instance.version=excluded.version-1 returning id
						), events as (
						  insert into ont_object_event(id,instance_id,run_id,version,kind,properties,creator_id,creator)
						  select gen_random_uuid(),d.id,?,d.version,d.kind,d.properties,?,?
						  from changed join differences d using(id) returning id
						)
						select count(*) filter(where kind='CREATE') as created,
						       count(*) filter(where kind in ('UPDATE','RESTORE')) as updated,
						       count(*) filter(where kind='UNCHANGED') as unchanged,
						       count(*) filter(where kind='UNCHANGED' and not same_scope) as rebases,
						       (select count(*) from rebase) as rebased,
						       count(*) filter(where kind='MISSING') as missing,(select count(*) from events) as applied
						from differences
						""",
				JSON.writeValueAsString(sourceFields), parseUuid(run.datasetId()), run.revision(), type, id,
				run.cursorField().isEmpty(), definition.titleProperty(), id, run.preview(), type, id, run.release(), id,
				actor.subject(), actor.recordName(), actor.subject(), actor.recordName(), run.preview(), id,
				actor.subject(), actor.recordName());
		int created = result.get("created", Integer.class);
		int updated = result.get("updated", Integer.class);
		int unchanged = result.get("unchanged", Integer.class);
		int missing = result.get("missing", Integer.class);
		if (created + updated + unchanged != expected
				|| result.get("rebased", Integer.class) != (run.preview() ? 0 : result.get("rebases", Integer.class))
				|| result.get("applied", Integer.class) != (run.preview() ? 0 : created + updated + missing))
			throw new BusinessException(409, "SYNC_CONCURRENT_CHANGE", "暂存不完整或实例已变更，请重新同步");
		if (created > 0)
			for (ObjectPropertyDTO property : definition.properties())
				if (property.required() && !"DATASET".equals(property.source()) && property.defaultValue().isBlank())
					throw new BusinessException(422, "SYNC_REQUIRED_PROPERTY",
							"新增对象缺少必填属性 " + property.code() + "，请配置默认值或调整属性来源");
		requireDslContext().execute("""
				update ont_object_sync_run set created=?,updated=?,unchanged=?,missing=? where id=?
				""", created, updated, unchanged, missing, id);
	}

	/**
	 * 持锁终结任务与清除暂存须同事务完成。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param id 同步运行标识
	 * @param status 目标终态
	 * @param issues 安全失败原因，成功时为空列表
	 * @param cursorValue 完整正式读取的提交值，其他情况为空串
	 * @return 已更新的运行记录
	 */
	public ObjectSyncRunDTO finish(AuthenticatedIdentity actor, String typeId, String id, String status,
			List<String> issues, String cursorValue) {
		DSLContext db = requireDslContext();
		int changed = db.execute(
				"""
						update ont_object_sync_run set status=?,issues=cast(? as jsonb),cursor_value=?,finished_at=clock_timestamp(),
						       updater_id=?,updater=?,update_time=clock_timestamp()
						where id=? and type_id=? and status='RUNNING'
						""",
				status, JSON.writeValueAsString(issues), cursorValue, actor.subject(), actor.recordName(),
				parseUuid(id), parseUuid(typeId));
		if (changed != 1)
			throw new BusinessException(409, "SYNC_NOT_ACTIVE", "同步已结束");
		db.execute("delete from ont_object_sync_stage where run_id=?", parseUuid(id));
		return lock(typeId, id);
	}

	/**
	 * 恢复进程中断遗留的运行，跳过仍持有提交锁的任务，避免与正常完成竞争。
	 * @param typeId 手动恢复仅检查指定类型，定时巡检传空值
	 * @return 本批回收的运行数
	 */
	public int recoverInterrupted(String typeId) {
		DSLContext db = requireDslContext();
		UUID type = typeId == null ? null : parseUuid(typeId);
		List<UUID> ids = db.fetch("""
				update ont_object_sync_run set status='FAILED',issues='["同步中断或超时，请重新执行"]',
				  finished_at=now(),update_time=now(),updater_id=null,updater='系统'
				where id in (select id from ont_object_sync_run where status='RUNNING'
				  and (cast(? as uuid) is null or type_id=?)
				  and started_at<now()-make_interval(secs => ?) order by started_at limit 20 for update skip locked)
				returning id
				""", type, type, this.dataReadProperties.timeoutSeconds() + 210L).getValues(0, UUID.class);
		for (UUID id : ids)
			db.execute("delete from ont_object_sync_stage where run_id=?", id);
		return ids.size();
	}

}
