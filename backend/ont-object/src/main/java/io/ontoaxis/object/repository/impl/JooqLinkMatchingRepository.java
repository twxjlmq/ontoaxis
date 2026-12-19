package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 通过已锁定的端点快照执行匹配、诊断及有效区间切换。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLinkMatchingRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String MATCHES = """
			 with incoming as (
			  select r.ordinal,s.id as source_id,t.id as target_id,r.properties
			  from ont_link_sync_stage r
			  left join ont_object_instance s on s.type_id=? and s.business_key=r.source_key and not s.deletion_candidate and s.deleted_at is null
			  left join ont_object_instance t on t.type_id=? and t.business_key=r.target_key and not t.deletion_candidate and t.deleted_at is null
			  where r.run_id=?
			 )
			""";

	/**
	 * 使用 PG 的集合操作，避免在 JVM 保存全量端点表。
	 * @param context 可缺省的事务数据库上下文
	 */
	public JooqLinkMatchingRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LINK_UNAVAILABLE", "关联存储不可用"));
	}

	/**
	 * 未填写可选外键表示无关联。读取额外一行用于检测截断，绝不按截断结果关闭旧边。
	 * @param actor 可信入口解析的负责人
	 * @param id 本次同步运行号
	 * @param definition 实际生效的双向定义及映射
	 * @param limit 本次最大关系行数
	 * @return 实际暂存行数，可能含一行溢出检测
	 */
	public int stageForeignKeys(AuthenticatedIdentity actor, String id, LinkDefinitionDTO definition, int limit) {
		boolean reverse = "ONE_TO_MANY".equals(definition.cardinality());
		String field = reverse ? definition.targetField() : definition.sourceField();
		return requireDslContext().execute(
				"""
						 with candidates as (
						  select i.id,i.business_key,i.properties->>cast(? as text) as foreign_key,i.properties
						  from ont_object_instance i where i.type_id=? and not i.deletion_candidate and i.deleted_at is null
						  and nullif(trim(i.properties->>cast(? as text)),'') is not null
						  order by i.id limit cast(? as bigint)+1
						 )
						 insert into ont_link_sync_stage(run_id,ordinal,source_key,target_key,properties,creator_id,creator)
						 select ?,row_number() over(order by id),
						 case when ? then foreign_key else business_key end,case when ? then business_key else foreign_key end,
						 coalesce((select jsonb_object_agg(k.key,c.properties->k.value) from jsonb_each_text(cast(? as jsonb)) k),'{}'::jsonb),?,?
						 from candidates c
						""",
				field, parseUuid(reverse ? definition.targetTypeId() : definition.sourceTypeId()), field, limit,
				parseUuid(id), reverse, reverse, JSON.writeValueAsString(definition.attributes()), actor.subject(),
				actor.recordName());
	}

	/**
	 * 按同一查询范围全量检查断链、重复和双向基数，诊断不返回未授权业务键。
	 * @param run 已验证归属的同步运行
	 * @param definition 实际生效的双向定义及映射
	 * @return 按来源行号排序的前二十项诊断
	 */
	public List<String> issues(LinkSyncRunDTO run, LinkDefinitionDTO definition) {
		// 仅全量同步会关闭本次未返回的边。增量只检查窗口内的端点，匹配时已排除待删除对象。
		if (run.cursorField().isEmpty() && requireDslContext().fetchSingle("""
				select exists(select 1 from ont_link_instance e
				join ont_object_instance s on s.id=e.source_id
				join ont_object_instance t on t.id=e.target_id
				where e.type_id=? and e.valid_to is null and (s.deletion_candidate or t.deletion_candidate))
				""", parseUuid(run.typeId())).get(0, Boolean.class))
			return List.of("已有关系包含待删除对象，请确认端点或显式解除该关系后重试");
		// 多对多关系由数据集和动作共同维护，来源刷新不得重新开启已由动作解除的关系。
		if ("DATASET".equals(definition.mode()) && requireDslContext()
			.fetchSingle(MATCHES + """
					select exists(select 1 from incoming r join ont_link_instance h
					  on h.source_id=r.source_id and h.target_id=r.target_id
					  where h.type_id=? and h.end_action_id is not null and not exists(
					    select 1 from ont_link_instance i where i.type_id=h.type_id and i.source_id=h.source_id
					      and i.target_id=h.target_id and i.valid_to is null))
					""", parseUuid(definition.sourceTypeId()), parseUuid(definition.targetTypeId()),
					parseUuid(run.id()), parseUuid(run.typeId()))
			.get(0, Boolean.class))
			return List.of("来源包含人工解除的关联，请核对来源或先通过动作重新建立关联");
		String cardinality = definition.cardinality();
		boolean uniqueSource = "ONE_TO_ONE".equals(cardinality) || "MANY_TO_ONE".equals(cardinality);
		boolean uniqueTarget = "ONE_TO_ONE".equals(cardinality) || "ONE_TO_MANY".equals(cardinality);
		return requireDslContext()
			.fetch(MATCHES + """
					 , checked as (
					 select ordinal,case
					  when source_id is null then '来源对象缺失或待删除'
					  when target_id is null then '目标对象缺失或待删除'
					  when count(*) over(partition by source_id,target_id)>1 then '两个端点重复关联'
					  when ? and count(*) over(partition by source_id)>1 then '来源端匹配多个目标，违反基数'
					  when ? and count(*) over(partition by target_id)>1 then '目标端匹配多个来源，违反基数'
					  end as issue from incoming
					 )
					 select ordinal,issue from checked where issue is not null order by ordinal limit 20
					""", parseUuid(definition.sourceTypeId()), parseUuid(definition.targetTypeId()),
					parseUuid(run.id()), uniqueSource, uniqueTarget)
			.map(row -> "第 " + row.get(0, Integer.class) + " 行 · " + row.get(1, String.class));
	}

	/**
	 * 将差异投影到运行汇总。属性变化等价于在同一业务时刻关闭旧区间并创建新区间。
	 * @param run 已验证归属的同步运行
	 * @param definition 实际生效的双向定义及映射
	 * @param expected 完整读取所交付的行数
	 * @return 依次为新建和关闭数量
	 */
	public int[] differences(LinkSyncRunDTO run, LinkDefinitionDTO definition, int expected) {
		Record row = requireDslContext().fetchSingle(
				MATCHES + """
						 , active as (select id,source_id,target_id,properties,
						         (? and create_action_id is not null) as manual from ont_link_instance where type_id=? and valid_to is null)
						 select count(r.ordinal),
						 count(*) filter(where r.ordinal is not null and (a.id is null or (not a.manual and a.properties<>r.properties))),
						 count(*) filter(where a.id is not null and not a.manual and ((? and r.ordinal is null) or a.properties<>r.properties))
						 from incoming r full join active a using(source_id,target_id)
						""",
				parseUuid(definition.sourceTypeId()), parseUuid(definition.targetTypeId()), parseUuid(run.id()),
				"DATASET".equals(definition.mode()), parseUuid(run.typeId()), run.cursorField().isEmpty());
		if (row.get(0, Integer.class) != expected)
			throw incomplete();
		return new int[] { row.get(1, Integer.class), row.get(2, Integer.class) };
	}

	/**
	 * 关闭与新建使用同一个数据库业务时间，不在图投影时重新赋值。
	 * @param actor 可信入口解析的负责人
	 * @param run 已验证归属的同步运行
	 * @param definition 实际生效的双向定义及映射
	 * @param counts 已校验的创建和关闭数量
	 */
	public void publish(AuthenticatedIdentity actor, LinkSyncRunDTO run, LinkDefinitionDTO definition, int[] counts) {
		var db = requireDslContext();
		var source = parseUuid(definition.sourceTypeId());
		var target = parseUuid(definition.targetTypeId());
		var id = parseUuid(run.id());
		var type = parseUuid(run.typeId());
		OffsetDateTime at = db.fetchSingle("select clock_timestamp()").get(0, OffsetDateTime.class);
		// 端点对是稳定键，增量只关闭同一端点对属性已变化的旧区间，未返回的边原样保留。
		int ended = db.execute(
				MATCHES + """
						 update ont_link_instance a set valid_to=?::timestamptz,version=version+1,updater_id=?,updater=?,update_time=?::timestamptz
						 where a.type_id=? and a.valid_to is null and (not ? or a.create_action_id is null) and not exists(
						  select 1 from incoming r where r.source_id=a.source_id and r.target_id=a.target_id and r.properties=a.properties)
						 and (? or exists(select 1 from incoming r where r.source_id=a.source_id and r.target_id=a.target_id))
						""",
				source, target, id, at, actor.subject(), actor.recordName(), at, type,
				"DATASET".equals(definition.mode()), run.cursorField().isEmpty());
		int created = db.execute(
				MATCHES + """
						 insert into ont_link_instance(id,type_id,run_id,release_no,source_id,target_id,properties,valid_from,creator_id,creator,updater_id,updater)
						 select gen_random_uuid(),?,?,?,r.source_id,r.target_id,r.properties,?::timestamptz,?,?,?,?
						 from incoming r where not exists(select 1 from ont_link_instance a where a.type_id=? and a.valid_to is null
						 and a.source_id=r.source_id and a.target_id=r.target_id)
						""",
				source, target, id, type, id, run.release(), at, actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName(), type);
		if (created != counts[0] || ended != counts[1])
			throw incomplete();
	}

	/**
	 * 校验数量与实际写入不匹配时要求回滚。
	 * @return 差异不一致异常
	 */
	private BusinessException incomplete() {
		return new BusinessException(409, "LINK_COUNT_MISMATCH", "关联匹配不完整或对象已变更，已有关系保持不变");
	}

}
