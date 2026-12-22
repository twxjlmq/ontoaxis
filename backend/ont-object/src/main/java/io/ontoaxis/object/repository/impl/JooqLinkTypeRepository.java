package io.ontoaxis.object.repository.impl;

import java.util.Set;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 关联类型目录和发布历史，端点类型及实例共用同一 PostgreSQL 事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLinkTypeRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String ENDPOINTS = """
			from ont_link_type l join ont_object_type s on s.id=l.source_type_id
			join ont_object_type t on t.id=l.target_type_id
			where l.issuer=? and l.deleted_at is null
			and s.issuer=l.issuer and s.subject=l.subject and s.deleted_at is null
			and t.issuer=l.issuer and t.subject=l.subject and t.deleted_at is null
			""";

	private static final String SCOPE = ENDPOINTS + " and l.subject=? ";

	private static final String FIELDS = """
			select l.id,l.version,l.definition::text as definition,
			 coalesce(nullif(trim(s.definition->>'pluralName'),''),s.definition->>'name') as source_name,
			 coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as target_name,
			 l.creator_id,l.creator,l.create_time,l.updater_id,l.updater,l.update_time
			""";

	private static final String SELECT = FIELDS + SCOPE;

	/**
	 * 只供执行已发布动作时解析关联。两端的写入资格由动作服务分别复核。
	 * @param actor 当前执行者
	 * @param id 动作绑定的关联
	 * @param source 动作来源类型
	 * @param lock 是否锁定关联
	 * @return 关联元数据
	 */
	public LinkTypeDTO forAction(AuthenticatedIdentity actor, String id, String source, boolean lock) {
		var row = requireDslContext().fetchOne(
				FIELDS + ENDPOINTS + " and l.id=? and s.id=? " + (lock ? " for update of l" : ""), actor.issuer(),
				parseUuid(id), parseUuid(source));
		if (row == null)
			throw missing();
		return mapLinkType(row);
	}

	private final ResourceAuditService resourceAuditService;

	/**
	 * 采用已有业务审计发布边界。
	 * @param context 可缺省的事务数据库上下文
	 * @param resourceAuditService 业务审计边界
	 */
	public JooqLinkTypeRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "LINK_UNAVAILABLE", "关联存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 在端点及负责人范围内先过滤再计数、分页。
	 * @param actor 可信入口解析的负责人
	 * @param query 类型名、端点或 API 名称关键字
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectTypeId 按端点类型过滤，空串查询全部
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 当前页与同范围总量
	 */
	public AccessPage<LinkTypeDTO> list(AuthenticatedIdentity actor, String query, String objectTypeId,
			boolean outgoingOnly, int page, int size) {
		var db = requireDslContext();
		UUID endpoint = objectTypeId.isBlank() ? null : parseUuid(objectTypeId);
		String criteria = """
				 and (cast(? as uuid) is null or l.source_type_id=? or l.target_type_id=?)
				 and position(lower(?) in lower(concat_ws(' ',l.code,l.definition->>'forwardName',l.definition->>'reverseName',
				 s.definition->>'pluralName',s.definition->>'name',t.definition->>'pluralName',t.definition->>'name'))) > 0
				""";
		long total = db
			.fetchSingle("select count(*) " + SCOPE + criteria, actor.issuer(), actor.subject(), endpoint, endpoint,
					outgoingOnly ? null : endpoint, query)
			.get(0, Long.class);
		var items = db
			.fetch(SELECT + criteria + " order by l.update_time desc,l.id limit ? offset ?", actor.issuer(),
					actor.subject(), endpoint, endpoint, outgoingOnly ? null : endpoint, query, size, (page - 1) * size)
			.map(this::mapLinkType);
		return new AccessPage<>(items, total);
	}

	/**
	 * 按负责人锁定发布目录，串行化类型修改、同步发起和解除。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @param lock 是否锁定目录行
	 * @return 当前关联类型
	 */
	public LinkTypeDTO loadLinkType(AuthenticatedIdentity actor, String id, boolean lock) {
		var row = requireDslContext().fetchOne(SELECT + " and l.id=?" + (lock ? " for update of l" : ""),
				actor.issuer(), actor.subject(), parseUuid(id));
		if (row == null)
			throw missing();
		return mapLinkType(row);
	}

	/**
	 * 历史版本保留建立时的端点名称和审计创建人。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @param release 固定的关联类型版本
	 * @return 指定的历史快照
	 */
	public LinkTypeDTO historical(AuthenticatedIdentity actor, String id, long release) {
		var row = requireDslContext().fetchOne("""
				select l.id,h.release_no as version,h.definition::text as definition,
				 coalesce(nullif(trim(s.definition->>'pluralName'),''),s.definition->>'name') as source_name,
				 coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as target_name,
				 h.creator_id,h.creator,h.create_time
				from ont_link_type l join ont_link_type_release h on h.type_id=l.id
				join ont_object_type s on s.id=(h.definition->>'sourceTypeId')::uuid
				join ont_object_type t on t.id=(h.definition->>'targetTypeId')::uuid
				where l.issuer=? and l.subject=? and l.id=? and l.deleted_at is null and h.release_no=?
				""", actor.issuer(), actor.subject(), parseUuid(id), release);
		if (row == null)
			throw missing();
		return new LinkTypeDTO(id, release, row.get("source_name", String.class), row.get("target_name", String.class),
				JSON.readValue(row.get("definition", String.class), LinkDefinitionDTO.class), creationAudit(row));
	}

	/**
	 * 不允许改变已建立事实的方向和基数。
	 * @param id 类型标识
	 * @return 存在当前或历史关系时为真
	 */
	public boolean hasInstances(String id) {
		return requireDslContext()
			.fetchSingle("select exists(select 1 from ont_link_instance where type_id=?)", parseUuid(id))
			.get(0, Boolean.class);
	}

	/**
	 * 端点锁与对象同步的提交锁相同，按标识排序避免正反关联死锁。
	 * @param actor 可信入口解析的负责人
	 * @param definition 实际生效的双向定义及映射
	 */
	public void lockEndpoints(AuthenticatedIdentity actor, LinkDefinitionDTO definition) {
		var source = parseUuid(definition.sourceTypeId());
		var target = parseUuid(definition.targetTypeId());
		int found = requireDslContext().fetch("""
				select id from ont_object_type where issuer=? and subject=? and id in (?,?) and deleted_at is null
				 and definition->>'visibility'<>'HIDDEN' order by id for update
				""", actor.issuer(), actor.subject(), source, target).size();
		if (found != (source.equals(target) ? 1 : 2))
			throw missing();
	}

	/**
	 * 目录与不可变定义快照一起写入。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @param version 期望版本，创建时为零
	 * @param definition 实际生效的双向定义及映射
	 */
	public void write(AuthenticatedIdentity actor, String id, long version, LinkDefinitionDTO definition) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var source = parseUuid(definition.sourceTypeId());
		var target = parseUuid(definition.targetTypeId());
		String json = JSON.writeValueAsString(definition);
		int count;
		try {
			count = version == 0
					? db.execute(
							"""
									 insert into ont_link_type(id,issuer,subject,code,source_type_id,target_type_id,definition,version,
									 creator_id,creator,updater_id,updater) values (?,?,?,?,?,?,cast(? as jsonb),1,?,?,?,?) on conflict do nothing
									""",
							key, actor.issuer(), actor.subject(), definition.code(), source, target, json,
							actor.subject(), actor.recordName(), actor.subject(), actor.recordName())
					: db.execute(
							"""
									 update ont_link_type set code=?,source_type_id=?,target_type_id=?,definition=cast(? as jsonb),version=version+1,
									 updater_id=?,updater=?,update_time=now() where id=? and issuer=? and subject=? and version=? and deleted_at is null
									""",
							definition.code(), source, target, json, actor.subject(), actor.recordName(), key,
							actor.issuer(), actor.subject(), version);
		}
		catch (org.springframework.dao.DuplicateKeyException ex) {
			throw new BusinessException(409, "DUPLICATE_LINK", "关联 API 名称已存在", ex);
		}
		if (count != 1)
			throw conflict();
		db.execute(
				"insert into ont_link_type_release(type_id,release_no,definition,creator_id,creator) values(?,?,cast(? as jsonb),?,?)",
				key, version + 1, json, actor.subject(), actor.recordName());
		resourceAuditService.record(actor, "LINK_TYPE", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 已持有关联历史或正在同步的类型禁止移除。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @param version 期望版本，创建时为零
	 */
	public void remove(AuthenticatedIdentity actor, String id, long version) {
		int n = requireDslContext().execute("""
				update ont_link_type l set deleted_at=now(),update_time=now(),updater_id=?,updater=?
				where l.id=? and l.issuer=? and l.subject=? and l.version=? and deleted_at is null
				 and not exists(select 1 from ont_action_type where link_type_id=l.id and deleted_at is null)
				 and not exists(select 1 from ont_link_instance where type_id=l.id)
				 and not exists(select 1 from ont_link_sync_run where type_id=l.id and status='RUNNING')
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), version);
		if (n != 1)
			throw new BusinessException(409, "LINK_IN_USE", "类型已变更或存在动作引用、关联实例、历史或运行中的同步");
		resourceAuditService.record(actor, "LINK_TYPE", id, "DELETE");
	}

	/**
	 * 读取固定列投影，还原当前定义或运行状态。
	 * @param row 已校验范围的查询结果
	 * @return 当前投影的业务数据
	 */
	private LinkTypeDTO mapLinkType(Record row) {
		return new LinkTypeDTO(row.get("id", String.class), row.get("version", Long.class),
				row.get("source_name", String.class), row.get("target_name", String.class),
				JSON.readValue(row.get("definition", String.class), LinkDefinitionDTO.class), recordAudit(row));
	}

	/**
	 * 对归属不符和资源缺失给出相同响应。
	 * @return 统一的不可见错误
	 */
	private BusinessException missing() {
		return new BusinessException(404, "LINK_MISSING", "关联或端点类型不存在或不可访问");
	}

	/**
	 * 返回可安全重试的版本冲突。
	 * @return 冲突异常
	 */
	private BusinessException conflict() {
		return new BusinessException(409, "LINK_CONFLICT", "关联版本已变更或 API 名称重复");
	}

	/**
	 * 按指定对象类型查询可浏览的关联，先检查两端类型再分页。
	 * @param actor 当前执行人
	 * @param typeId 指定端点类型
	 * @param linkIds 允许的关联类型，个人调用传 null
	 * @param objectTypes 允许的对象类型，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @param readable 受保护且当前主体可读取的类型
	 * @return 可见的关联目录及总量
	 */
	public AccessPage<LinkTypeDTO> browse(AuthenticatedIdentity actor, String typeId, Set<String> linkIds,
			Set<String> objectTypes, int page, int size, Set<String> readable) {
		var db = requireDslContext();
		var endpoint = parseUuid(typeId);
		String scope = """
				and (s.id=? or t.id=?) and s.definition->>'visibility'<>'HIDDEN' and t.definition->>'visibility'<>'HIDDEN'
				and not exists(select 1 from ont_object_security p where p.enabled and p.type_id in (s.id,t.id)
				    and not jsonb_exists(?::jsonb, p.type_id::text))
				and (?::jsonb is null or jsonb_exists(?::jsonb, l.id::text))
				and (?::jsonb is null or (jsonb_exists(?::jsonb, s.id::text) and jsonb_exists(?::jsonb, t.id::text)))
				""";
		String shared = JSON.writeValueAsString(readable);
		String links = linkIds == null ? null : JSON.writeValueAsString(linkIds);
		String types = objectTypes == null ? null : JSON.writeValueAsString(objectTypes);
		long total = db
			.fetchSingle("select count(*) " + SCOPE + scope, actor.issuer(), actor.subject(), endpoint, endpoint,
					shared, links, links, types, types, types)
			.get(0, Long.class);
		var rows = db.fetch(SELECT + scope + " order by l.id limit ? offset ?", actor.issuer(), actor.subject(),
				endpoint, endpoint, shared, links, links, types, types, types, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(this::mapLinkType), total);
	}

}
