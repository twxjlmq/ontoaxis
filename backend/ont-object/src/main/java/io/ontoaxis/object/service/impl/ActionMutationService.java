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
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqActionMutationRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.repository.impl.JooqObjectInstanceRepository;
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

	private final JooqObjectInstanceRepository instances;

	private final JooqActionMutationRepository mutations;

	private final LinkMappingService mapping;

	/**
	 * @param types 类型和发布版本
	 * @param links 关联及端点锁
	 * @param instances 有效实例查询
	 * @param mutations 动作写入
	 * @param mapping 外键类型及属性映射兼容性检查
	 */
	public ActionMutationService(JooqObjectTypeRepository types, JooqLinkTypeRepository links,
			JooqObjectInstanceRepository instances, JooqActionMutationRepository mutations,
			LinkMappingService mapping) {
		this.types = types;
		this.links = links;
		this.instances = instances;
		this.mutations = mutations;
		this.mapping = mapping;
	}

	/**
	 * 在动作类型保存事务中锁住被引用的类型。
	 * @param actor 当前发布人
	 * @param definition 待保存的定义
	 */
	public void validate(AuthenticatedIdentity actor, ActionDefinitionDTO definition) {
		validate(actor, definition, true);
	}

	/** 外部页面发布检查时仅复核引用，动作定义写入事务才锁住引用类型。 */
	void validate(AuthenticatedIdentity actor, ActionDefinitionDTO definition, boolean lock) {
		link(actor, definition, lock);
		var type = visible(actor, definition.typeId());
		new ActionFields(types.definition(type, 0)).validate(definition);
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
		var relation = link(actor, definition, !preview);
		var type = visible(actor, definition.typeId());
		var model = types.definition(type, 0);
		var fields = new ActionFields(model);
		fields.validate(definition);
		var patch = fields.patch(definition, request.values());
		boolean create = "CREATE".equals(definition.effect());
		checkTarget(request.objectId(), request.objectVersion(), !create);
		checkTarget(request.targetId(), request.targetVersion(), relation != null);
		checkTarget(request.linkId(), request.linkVersion(), "UNLINK".equals(definition.effect()));
		if (create)
			return create(actor, type, model, request, patch, preview);
		var source = instance(type.id(), request.objectId(), request.objectVersion(), fields, model.titleProperty());
		fields.checkCondition(definition, source.properties());
		if (relation != null)
			return changeLink(actor, relation, request, model, source, preview);
		boolean delete = "DELETE".equals(definition.effect());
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
			mutations.checkForeignKeys(source, changes, "");
			references(actor, model, patch, preview);
		}
		var after = delete ? Map.<String, String>of() : merged(source.properties(), patch);
		if (!preview)
			mutations.update(actor, request.requestId(), type.id(), source,
					delete ? source.title() : title(model, after, source.businessKey()), patch, delete);
		return new ActionResultDTO(source.id(), source.version() + 1, "", source.properties(), after);
	}

	/**
	 * @param actor 执行人
	 * @param type 当前类型版本
	 * @param model 当前属性定义
	 * @param request 动作请求
	 * @param values 包含模型默认值的初始属性
	 * @param preview 是否只校验
	 * @return 预览阶段不分配正式对象标识
	 */
	private ActionResultDTO create(AuthenticatedIdentity actor, ObjectTypeSummaryDTO type,
			ObjectTypeDefinitionDTO model, ActionRequestDTO request, Map<String, String> values, boolean preview) {
		var key = values.get(model.identity().getFirst());
		mutations.checkKey(type.id(), key);
		references(actor, model, values, preview);
		String id = preview ? ""
				: mutations.create(actor, request.requestId(), type, key, title(model, values, key), values);
		var after = merged(Map.of(), values);
		after.keySet().retainAll(new ActionFields(model).codes());
		return new ActionResultDTO(id, 1, "", Map.of(), after);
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

	/**
	 * @param actor 当前负责人
	 * @param action 动作定义
	 * @param lock 发布或执行时锁定资源，预览时不加锁
	 * @return 关联动作的定义，普通对象动作返回空
	 */
	private LinkTypeDTO link(AuthenticatedIdentity actor, ActionDefinitionDTO action, boolean lock) {
		if (!Set.of("LINK", "UNLINK").contains(action.effect())) {
			if (!action.linkTypeId().isEmpty())
				throw invalid("普通对象动作不能指定关联类型");
			if (lock)
				types.lockStatus(actor, action.typeId());
			return null;
		}
		var relation = links.get(actor, action.linkTypeId(), lock);
		var definition = relation.definition();
		if (!action.typeId().equals(definition.sourceTypeId()))
			throw invalid("关联类型来源与当前对象类型不匹配");
		if (lock)
			links.lockEndpoints(actor, definition);
		visible(actor, definition.targetTypeId());
		if ("FOREIGN_KEY".equals(definition.mode())) {
			mapping.resolve(actor, definition);
			boolean reverse = "ONE_TO_MANY".equals(definition.cardinality());
			var owner = visible(actor, reverse ? definition.targetTypeId() : definition.sourceTypeId());
			var foreign = new ActionFields(types.definition(owner, 0))
				.writable(reverse ? definition.targetField() : definition.sourceField(), false);
			if ("UNLINK".equals(action.effect()) && foreign.required())
				throw invalid("必填外键不能通过解除关联清空");
		}
		return relation;
	}

	/**
	 * 维护外键的动作必须在同一事务写入外键属性、对象事件及关系。多对多只写关系。
	 * @param actor 当前负责人
	 * @param type 关联类型与方向
	 * @param request 绑定两端预期版本的请求
	 * @param sourceModel 来源对象定义
	 * @param source 来源实例
	 * @param preview 是否只校验
	 * @return 关联建立或解除的影响
	 */
	private ActionResultDTO changeLink(AuthenticatedIdentity actor, LinkTypeDTO type, ActionRequestDTO request,
			ObjectTypeDefinitionDTO sourceModel, ObjectInstanceDTO source, boolean preview) {
		var link = type.definition();
		var targetModel = types.definition(visible(actor, link.targetTypeId()), 0);
		var target = instance(link.targetTypeId(), request.targetId(), request.targetVersion(),
				new ActionFields(targetModel), targetModel.titleProperty());
		boolean unlink = !request.linkId().isEmpty();
		if (!unlink && (source.deletionCandidate() || target.deletionCandidate()))
			throw invalid("待删除对象不能建立新关联");
		mutations.checkLink(type, request, unlink);
		var attributes = new LinkedHashMap<String, String>();
		boolean reverse = "ONE_TO_MANY".equals(link.cardinality());
		var owner = reverse ? target : source;
		var model = reverse ? targetModel : sourceModel;
		Map<String, String> before = owner.properties();
		Map<String, String> after = before;
		long version = source.version();
		if ("FOREIGN_KEY".equals(link.mode())) {
			String key = reverse ? source.businessKey() : target.businessKey();
			String field = reverse ? link.targetField() : link.sourceField();
			String current = before.get(field);
			if (current != null && !current.isBlank() && !current.equals(key))
				throw new BusinessException(409, "FOREIGN_KEY_CONFLICT", "外键已指向其他对象，请检查现有关联");
			var patch = new LinkedHashMap<String, String>();
			var foreign = new ActionFields(model).writable(field, false);
			patch.put(field, unlink ? null : PropertyValues.normalize(foreign, key));
			mutations.checkForeignKeys(owner, java.util.List.of(field), request.linkId());
			after = merged(before, patch);
			for (var attribute : link.attributes().entrySet())
				attributes.put(attribute.getKey(), after.get(attribute.getValue()));
			if (!after.equals(before)) {
				if (!preview)
					mutations.update(actor, request.requestId(), reverse ? link.targetTypeId() : link.sourceTypeId(),
							owner, title(model, after, owner.businessKey()), patch, false);
				if (!reverse || source.id().equals(target.id()))
					version++;
			}
		}
		String linkId = preview ? request.linkId() : mutations.changeLink(actor, type, request, attributes);
		return new ActionResultDTO(source.id(), version, linkId, before, after);
	}

	/**
	 * @param actor 负责人
	 * @param id 对象类型
	 * @return 当前可见的对象类型
	 */
	private ObjectTypeSummaryDTO visible(AuthenticatedIdentity actor, String id) {
		var type = types.get(actor, id);
		if ("HIDDEN".equals(type.visibility()))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "动作目标不可用");
		return type;
	}

	/**
	 * @param type 授权类型
	 * @param id 实例标识
	 * @param version 预期版本
	 * @param fields 可见字段
	 * @param title 展示属性
	 * @return 版本匹配的实例
	 */
	private ObjectInstanceDTO instance(String type, String id, long version, ActionFields fields, String title) {
		var item = instances.get(type, id, fields.codes(), title);
		if (item.version() != version)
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
