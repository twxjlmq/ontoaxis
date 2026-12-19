package io.ontoaxis.object.repository.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityMaskDTO;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.type.TypeReference;

/**
 * 对象策略与类型共用事务和类型行锁，安全配置无需复制实例或上游映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectSecurityRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final TypeReference<Map<String, String>> STRINGS = new TypeReference<>() {
	};

	private final ResourceAuditService resourceAuditService;

	/** 配置与审计均归属对象模块。 */
	public JooqObjectSecurityRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "OBJECT_SECURITY_UNAVAILABLE", "对象策略存储暂不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/** 已启用类型的当前策略及类型信息。 */
	public record Stored(ObjectSecurityDTO policy, Map<String, String> applications,
			ObjectTypeDefinitionDTO definition) {
	}

	/** 只用于判断高风险入口是否需关闭。 */
	public boolean protectedType(String typeId) {
		return requireDslContext().fetchOne("select 1 from ont_object_security where type_id=? and enabled",
				parseUuid(typeId)) != null;
	}

	/** 由负责人调用，只获取配置，不要求策略已生效。 */
	public ObjectSecurityDTO read(String typeId, long typeVersion) {
		var row = requireDslContext().fetchOne("select * from ont_object_security where type_id=?", parseUuid(typeId));
		return row == null ? new ObjectSecurityDTO(0, typeVersion, false, List.of(), List.of(), null)
				: policy(row, typeVersion);
	}

	/** 先读取启用记录，显式区分未启用、无权和模型已过期。 */
	public Stored active(AuthenticatedIdentity actor, String typeId) {
		var row = requireDslContext().fetchOne("""
				select s.*,t.definition,t.issuer,t.version as current_version,t.deleted_at
				from ont_object_security s join ont_object_type t on t.id=s.type_id where s.type_id=? and s.enabled
				""", parseUuid(typeId));
		if (row == null)
			return null;
		if (!actor.issuer().equals(row.get("issuer", String.class)) || row.get("deleted_at") != null
				|| !row.get("type_version", Long.class).equals(row.get("current_version", Long.class)))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "对象类型或版本不存在");
		return new Stored(policy(row, row.get("type_version", Long.class)),
				JSON.readValue(row.get("applications", String.class), STRINGS),
				JSON.readValue(row.get("definition", String.class), ObjectTypeDefinitionDTO.class));
	}

	/** 同一快照批量检查受保护的类型。避免对每个类型分别读取定义。 */
	public void activeTypes(String issuer, BiConsumer<String, Stored> consumer) {
		var rows = requireDslContext().fetch("""
				select s.*,t.definition from ont_object_security s join ont_object_type t on t.id=s.type_id
				where s.enabled and t.issuer=? and t.deleted_at is null and t.version=s.type_version
				and t.definition->>'visibility'<>'HIDDEN'
				""", issuer);
		for (var row : rows)
			consumer.accept(row.get("type_id", String.class),
					new Stored(policy(row, row.get("type_version", Long.class)),
							JSON.readValue(row.get("applications", String.class), STRINGS),
							JSON.readValue(row.get("definition", String.class), ObjectTypeDefinitionDTO.class)));
	}

	/** 仅在安全预览时读取指定的类型内样本，不输出任何属性值。 */
	public Map<String, String> sample(String typeId, String objectId) {
		var row = requireDslContext().fetchOne(
				"select properties from ont_object_instance where id=? and type_id=? and deleted_at is null",
				parseUuid(objectId), parseUuid(typeId));
		if (row == null)
			throw new BusinessException(404, "OBJECT_SECURITY_SAMPLE", "样本对象不可用");
		return JSON.readValue(row.get("properties", String.class), STRINGS);
	}

	/** 已持有类型行锁。新增或替换时仍检查策略预期版本。 */
	public ObjectSecurityDTO save(AuthenticatedIdentity actor, String typeId, ObjectSecurityDTO policy,
			Map<String, String> applications) {
		var db = requireDslContext();
		var id = parseUuid(typeId);
		String rules = JSON.writeValueAsString(policy.rules());
		String masks = JSON.writeValueAsString(policy.masks());
		String clients = JSON.writeValueAsString(applications);
		var row = policy.version() == 0
				? db.fetchOne(
						"""
								insert into ont_object_security(type_id,version,type_version,enabled,rules,masks,applications,creator_id,creator,updater_id,updater)
								values(?,1,?,?,?::jsonb,?::jsonb,?::jsonb,?,?,?,?) on conflict(type_id) do nothing returning *
								""",
						id, policy.typeVersion(), policy.enabled(), rules, masks, clients, actor.subject(),
						actor.recordName(), actor.subject(), actor.recordName())
				: db.fetchOne(
						"""
								update ont_object_security set version=version+1,type_version=?,enabled=?,rules=?::jsonb,masks=?::jsonb,
								applications=?::jsonb,updater_id=?,updater=?,update_time=now() where type_id=? and version=? returning *
								""",
						policy.typeVersion(), policy.enabled(), rules, masks, clients, actor.subject(),
						actor.recordName(), id, policy.version());
		if (row == null)
			throw new BusinessException(409, "OBJECT_SECURITY_CHANGED", "安全策略已变更，请刷新后重试");
		resourceAuditService.record(actor, "OBJECT_SECURITY", typeId, policy.version() == 0 ? "CREATE" : "UPDATE");
		return policy(row, policy.typeVersion());
	}

	private ObjectSecurityDTO policy(Record row, long typeVersion) {
		return new ObjectSecurityDTO(row.get("version", long.class), typeVersion, row.get("enabled", boolean.class),
				row.get("type_version", long.class) != typeVersion,
				List.of(JSON.readValue(row.get("rules", String.class), ObjectSecurityRuleDTO[].class)),
				List.of(JSON.readValue(row.get("masks", String.class), ObjectSecurityMaskDTO[].class)),
				recordAudit(row));
	}

}
