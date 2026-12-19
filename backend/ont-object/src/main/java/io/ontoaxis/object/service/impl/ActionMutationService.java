package io.ontoaxis.object.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqActionMutationRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;

import org.springframework.stereotype.Service;

/**
 * 由动作发布或执行服务在其业务事务内调用。锁顺序与同步提交一致，先锁关联类型，再按主键锁两端类型。 预览只读取业务状态，正式提交重新解析当前模型、属性及对象版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionMutationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ActionMutationService.class);

	private final JooqObjectTypeRepository types;

	private final JooqLinkTypeRepository links;

	private final ObjectExplorerService objects;

	private final ObjectSecurityService security;

	private final JooqActionMutationRepository mutations;

	private final LinkMappingService mapping;

	/**
	 * @param types 类型和发布版本
	 * @param links 关联及端点锁
	 * @param objects 带权限及字段投影的实例查询
	 * @param security 受保护类型与执行人的授权范围
	 * @param mutations 动作写入
	 * @param mapping 外键类型及属性映射兼容性检查
	 */
	public ActionMutationService(JooqObjectTypeRepository types, JooqLinkTypeRepository links,
			ObjectExplorerService objects, ObjectSecurityService security, JooqActionMutationRepository mutations,
			LinkMappingService mapping) {
		this.types = types;
		this.links = links;
		this.objects = objects;
		this.security = security;
		this.mutations = mutations;
		this.mapping = mapping;
	}

	/** 当前执行人可用的模型与行策略，不能用发布人的身份替代执行人。 */
	private record Endpoint(ObjectTypeSummaryDTO type, ObjectTypeDefinitionDTO model, ObjectSecurityPlanDTO plan) {
	}

	private record Binding(Endpoint source, LinkTypeDTO relation, Endpoint target) {
	}

	/** 保存动作仍要求拥有其引用的类型，发布权限不授予实例写入资格。 */
	void validatePublication(AuthenticatedIdentity actor, ActionDefinitionDTO definition) {
		bind(actor, definition, true, true);
	}

	/**
	 * 在执行事务中锁住引用的类型并重新解析权限。
	 * @param actor 当前执行人
	 * @param definition 已发布的定义
	 */
	public void validate(AuthenticatedIdentity actor, ActionDefinitionDTO definition) {
		validate(actor, definition, true);
	}

	/** 回滚场景可在提交前任意查询临时状态，不能据此获得新的行或属性权限。 */
	void validateScenario(AuthenticatedIdentity actor, ActionDefinitionDTO definition) {
		var binding = bind(actor, definition, true, false);
		if (binding.source().plan().protectedType() || binding.target().plan().protectedType())
			throw new BusinessException(403, "OBJECT_WRITE_DENIED", "受保护对象请通过单独的动作提交");
	}

	/** 外部页面绑定仅复核引用，不占用写锁。 */
	void validate(AuthenticatedIdentity actor, ActionDefinitionDTO definition, boolean lock) {
		bind(actor, definition, lock, false);
	}

	/**
	 * 仅允许读取当前发布版本和当前模型都可见的字段。
	 * @param actor 当前执行人
	 * @param typeId 类型标识
	 * @param release 绑定时的发布版本
	 * @param property 属性编码
	 */
	void validateProperty(AuthenticatedIdentity actor, String typeId, long release, String property) {
		var schema = this.objects.schema(actor, typeId, 0);
		if (release <= 0 || schema.summary().publishedVersion() != release
				|| !new ActionFields(schema.definition()).codes().contains(property)
				|| !new ActionFields(this.types.definition(schema.summary(), release)).codes().contains(property))
			throw new BusinessException(409, "ONTOLOGY_PROPERTY_CHANGED", "对象类型版本或可见属性已变化，请重新选择");
	}

	/**
	 * 在同一场景事务中读取前序变更，沿用动作执行时的模型、属性和版本检查。
	 * @param actor 当前执行人
	 * @param typeId 对象类型
	 * @param objectId 已解析的对象标识
	 * @param version 零表示读取当前值，正数表示校验预期版本
	 * @param lock 正式执行时锁住依赖类型，避免读后又被并发命令改写
	 * @return 当前动作可见的对象
	 */
	ObjectInstanceDTO read(AuthenticatedIdentity actor, String typeId, String objectId, long version, boolean lock) {
		if (lock)
			this.mutations.lockTypes(actor, typeId, typeId);
		return instance(actor, typeId, objectId, version);
	}

	/**
	 * @param actor 已重新鉴权的动作执行人
	 * @param definition 服务端读取的动作定义
	 * @param request 预期版本与用户参数
	 * @param preview 为真时不写入任何实例或事件
	 * @return 可见属性的变更结果
	 */
	public ActionResultDTO apply(AuthenticatedIdentity actor, ActionDefinitionDTO definition, ActionRequestDTO request,
			boolean preview) {
		LOG.debug("校验动作效果 requestId={} effect={} preview={}", request.requestId(), definition.effect(), preview);
		var binding = bind(actor, definition, !preview, false);
		var endpoint = binding.source();
		var relation = binding.relation();
		var type = endpoint.type();
		var model = endpoint.model();
		var plan = endpoint.plan();
		var fields = new ActionFields(model);
		var patch = fields.patch(definition, request.values());
		boolean create = "CREATE".equals(definition.effect());
		checkTarget(request.objectId(), request.objectVersion(), !create);
		checkTarget(request.targetId(), request.targetVersion(), relation != null);
		checkTarget(request.linkId(), request.linkVersion(), "UNLINK".equals(definition.effect()));
		if (create) {
			var values = merged(Map.of(), patch);
			plan.requireWrite(definition.effect(), Map.of(), values, patch.keySet());
			return createObject(actor, type, model, request, values, preview, plan);
		}
		var source = current(actor, endpoint, request.objectId(), request.objectVersion());
		boolean delete = "DELETE".equals(definition.effect());
		var after = delete ? Map.<String, String>of() : merged(source.properties(), patch);
		plan.requireWrite(definition.effect(), source.properties(), after, patch.keySet());
		fields.checkCondition(definition, source.properties());
		if (relation != null)
			return changeLink(actor, binding, request, source, preview);
		if (delete)
			mutations.checkDelete(source.id(), !preview);
		else {
			if (!"EDIT".equals(definition.effect()))
				throw invalid("不支持此动作规则");
			var changes = patch.keySet()
				.stream()
				.filter(key -> !Objects.equals(patch.get(key), source.properties().get(key)))
				.toList();
			if (changes.isEmpty())
				throw invalid("请至少修改一项属性");
			mutations.checkProtectedKeys(type.id(), changes, "");
			mutations.checkForeignKeys(source, changes, "");
			references(actor, model, patch, preview);
		}

		if (!preview)
			mutations.update(actor, request.requestId(), type.id(), source,
					delete ? source.title() : title(model, after, source.businessKey()), patch, delete);
		return new ActionResultDTO(source.id(), source.version() + 1, "", plan.project(source.properties()),
				plan.projectChange(source.properties(), after));
	}

	/**
	 * @param actor 执行人
	 * @param type 当前类型版本
	 * @param model 当前属性定义
	 * @param request 动作请求
	 * @param values 包含模型默认值的初始属性
	 * @param preview 是否只校验
	 * @param plan 创建人的有效权限
	 * @return 预览阶段不分配正式对象标识
	 */
	private ActionResultDTO createObject(AuthenticatedIdentity actor, ObjectTypeSummaryDTO type,
			ObjectTypeDefinitionDTO model, ActionRequestDTO request, Map<String, String> values, boolean preview,
			ObjectSecurityPlanDTO plan) {
		var key = values.get(model.identity().getFirst());
		mutations.checkProtectedKeys(type.id(), values.keySet(), "");
		mutations.checkKey(type.id(), key);
		references(actor, model, values, preview);
		String id = preview ? "" : mutations.create(actor, OntologySnapshot.newEntityId(), request.requestId(), type,
				key, title(model, values, key), values);
		var after = merged(Map.of(), values);
		after.keySet().retainAll(new ActionFields(model).codes());
		return new ActionResultDTO(id, 1, "", Map.of(), plan.project(after));
	}

	/**
	 * @param actor 执行人
	 * @param model 当前类型
	 * @param patch 仅核验这次设置的引用值
	 * @param preview 预览阶段不需要锁定目标
	 */
	private void references(AuthenticatedIdentity actor, ObjectTypeDefinitionDTO model, Map<String, String> patch,
			boolean preview) {
		var refs = new LinkedHashMap<String, String>();
		for (var field : model.properties())
			if ("REFERENCE".equals(field.type()) && patch.get(field.code()) != null)
				refs.put(field.code(), field.referenceTypeId());
		mutations.checkReferences(actor, refs, patch, !preview);
	}

	/** 按动作、关联、类型的顺序加锁。发布与执行共享模型校验，仅执行需要当前数据权限。 */
	private Binding bind(AuthenticatedIdentity actor, ActionDefinitionDTO action, boolean lock, boolean publication) {
		boolean linked = Set.of("LINK", "UNLINK").contains(action.effect());
		if (linked == action.linkTypeId().isEmpty())
			throw invalid("请检查动作与关联类型");
		LinkTypeDTO relation = null;
		String targetId = action.typeId();
		if (linked) {
			relation = publication ? links.loadLinkType(actor, action.linkTypeId(), lock)
					: links.forAction(actor, action.linkTypeId(), action.typeId(), lock);
			if (!action.typeId().equals(relation.definition().sourceTypeId()))
				throw invalid("关联类型来源与当前对象类型不匹配");
			targetId = relation.definition().targetTypeId();
		}
		if (lock)
			mutations.lockTypes(actor, action.typeId(), targetId);
		var source = endpoint(actor, action.typeId(), action.effect(), publication);
		var target = targetId.equals(action.typeId()) ? source
				: endpoint(actor, targetId, action.effect(), publication);
		if (!publication && source.plan().protectedType()) {
			var plan = source.plan();
			if (!action.conditionField().isEmpty() && !plan.searchable().contains(action.conditionField()))
				throw denied();
			var writable = new java.util.HashSet<>(action.parameters());
			writable.addAll(action.defaults().keySet());
			if ("CREATE".equals(action.effect()))
				source.model()
					.properties()
					.stream()
					.filter(field -> !field.defaultValue().isEmpty())
					.forEach(field -> writable.add(field.code()));
			requireFields(plan, action.effect(), writable);
		}
		new ActionFields(source.model()).validate(action);
		if (linked && "FOREIGN_KEY".equals(relation.definition().mode())) {
			var link = relation.definition();
			mapping.resolve(actor, link, source.model(), target.model());
			boolean reverse = "ONE_TO_MANY".equals(link.cardinality());
			var owner = reverse ? target : source;
			var referenced = reverse ? source : target;
			String field = reverse ? link.targetField() : link.sourceField();
			if (!publication) {
				requireFields(owner.plan(), action.effect(), Set.of(field));
				if (referenced.plan().protectedType()
						&& !referenced.plan().searchable().contains(referenced.model().identity().getFirst()))
					throw denied();
			}
			var foreign = new ActionFields(owner.model()).writable(field, false);
			if ("UNLINK".equals(action.effect()) && foreign.required())
				throw invalid("必填外键不能通过解除关联清空");
		}
		return new Binding(source, relation, target);
	}

	/** 发布只读负责人模型，执行先核验操作资格，未启用策略时仍限定负责人。 */
	private Endpoint endpoint(AuthenticatedIdentity actor, String id, String effect, boolean publication) {
		var plan = publication ? null : security.plan(actor, id);
		boolean shared = !publication && plan.protectedType();
		if (shared && !plan.operations().contains(effect))
			throw denied();
		var type = shared ? types.authorizedType(actor, id) : types.loadTypeSummary(actor, id);
		if ("HIDDEN".equals(type.visibility()))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "动作目标不可用");
		return new Endpoint(type, types.definition(type, 0), plan);
	}

	/** 绑定时过滤该操作绝不可能写入的字段，具体行还须在执行时检查。 */
	private void requireFields(ObjectSecurityPlanDTO plan, String effect, Set<String> fields) {
		if (!plan.protectedType())
			return;
		var pending = new java.util.HashSet<>(fields);
		for (var rule : plan.rules())
			if (rule.operations().contains(effect))
				pending.removeAll(rule.editable());
		if (!pending.isEmpty() || !plan.readable().containsAll(fields))
			throw denied();
	}

	private BusinessException denied() {
		LOG.warn("动作缺少对象操作权限或属性权限");
		return new BusinessException(403, "OBJECT_WRITE_DENIED", "当前对象或属性不允许执行此操作");
	}

	/**
	 * 维护外键的动作必须在同一事务写入外键属性、对象事件及关系。多对多只写关系。
	 * @param actor 当前负责人
	 * @param binding 两端的模型、权限及关联方向
	 * @param request 绑定两端预期版本的请求
	 * @param source 来源实例
	 * @param preview 是否只校验
	 * @return 关联建立或解除的影响
	 */
	private ActionResultDTO changeLink(AuthenticatedIdentity actor, Binding binding, ActionRequestDTO request,
			ObjectInstanceDTO source, boolean preview) {
		var type = binding.relation();
		var link = type.definition();
		var target = current(actor, binding.target(), request.targetId(), request.targetVersion());
		boolean unlink = !request.linkId().isEmpty();
		String effect = unlink ? "UNLINK" : "LINK";
		binding.target().plan().requireWrite(effect, target.properties(), target.properties(), Set.of());
		if (!unlink && (source.deletionCandidate() || target.deletionCandidate()))
			throw invalid("待删除对象不能建立新关联");

		var attributes = new LinkedHashMap<String, String>();
		boolean reverse = "ONE_TO_MANY".equals(link.cardinality());
		var owner = reverse ? target : source;
		var endpoint = reverse ? binding.target() : binding.source();
		var model = endpoint.model();
		var plan = endpoint.plan();
		Map<String, String> before = owner.properties();
		Map<String, String> after = before;
		long version = source.version();
		if ("FOREIGN_KEY".equals(link.mode())) {
			String key = reverse ? source.businessKey() : target.businessKey();
			String field = reverse ? link.targetField() : link.sourceField();
			var patch = new LinkedHashMap<String, String>();
			var foreign = new ActionFields(model).writable(field, false);
			patch.put(field, unlink ? null : PropertyValues.normalize(foreign, key));
			after = merged(before, patch);
			plan.requireWrite(effect, before, after, Set.of(field));
			String current = before.get(field);
			if (current != null && !current.isBlank() && !current.equals(key))
				throw new BusinessException(409, "FOREIGN_KEY_CONFLICT", "外键已指向其他对象，请检查现有关联");
			mutations.checkLink(type, request, unlink);
			mutations.checkForeignKeys(owner, java.util.List.of(field), request.linkId());
			for (var attribute : link.attributes().entrySet())
				attributes.put(attribute.getKey(), after.get(attribute.getValue()));
			if (!after.equals(before)) {
				// 同一属性可能参与多种关系，本次只获得当前关联的写入资格。
				mutations.checkProtectedKeys(endpoint.type().id(), Set.of(field), type.id());
				if (!preview)
					mutations.update(actor, request.requestId(), reverse ? link.targetTypeId() : link.sourceTypeId(),
							owner, title(model, after, owner.businessKey()), patch, false);
				if (!reverse || source.id().equals(target.id()))
					version++;
			}
		}
		else
			mutations.checkLink(type, request, unlink);
		String linkId = preview ? request.linkId()
				: mutations.changeLink(actor, OntologySnapshot.newEntityId(), type, request, attributes);
		return new ActionResultDTO(source.id(), version, linkId, plan.project(before),
				plan.projectChange(before, after));
	}

	/** 用真实属性计算补丁，禁止把浏览器投影中的掩码写回事实表。 */
	private ObjectInstanceDTO current(AuthenticatedIdentity actor, Endpoint endpoint, String id, long version) {
		if (!endpoint.plan().protectedType())
			return instance(actor, endpoint.type().id(), id, version);
		var item = mutations.current(endpoint.type().id(), id, endpoint.plan());
		if (item.version() != version)
			throw new BusinessException(409, "ACTION_VERSION_CONFLICT", "对象已变化，请刷新后重新提交");
		return item;
	}

	/**
	 * @param actor 当前执行人
	 * @param type 授权类型
	 * @param id 实例标识
	 * @param version 预期版本，零值表示场景读取最新版本
	 * @return 版本匹配的实例
	 */
	private ObjectInstanceDTO instance(AuthenticatedIdentity actor, String type, String id, long version) {
		var item = this.objects.instance(actor, type, id);
		if (version != 0 && item.version() != version)
			throw new BusinessException(409, "ACTION_VERSION_CONFLICT", "对象已变化，请刷新后重新提交");
		return item;
	}

	/**
	 * @param id 目标标识
	 * @param version 预期版本
	 * @param expected 动作规则是否要求该目标
	 */
	private void checkTarget(String id, long version, boolean expected) {
		if (expected ? id.isBlank() || version <= 0 : !id.isEmpty() || version != 0)
			throw invalid("请核对动作所需的对象、关联和预期版本");
	}

	/** 合并补丁时不向客户端暴露用于清空属性的内部空值。 */
	private Map<String, String> merged(Map<String, String> before, Map<String, String> patch) {
		var result = new LinkedHashMap<>(before);
		patch.forEach((key, value) -> {
			if (value == null)
				result.remove(key);
			else
				result.put(key, value);
		});
		return result;
	}

	/** 标题键为空时沿用对象浏览器的业务键展示规则。 */
	private String title(ObjectTypeDefinitionDTO model, Map<String, String> values, String key) {
		String value = values.get(model.titleProperty());
		return value == null || value.isBlank() ? key : value;
	}

	/** 对用户输入返回受控的校验错误。 */
	private BusinessException invalid(String reason) {
		return new BusinessException(422, "ACTION_INVALID", reason);
	}

}
