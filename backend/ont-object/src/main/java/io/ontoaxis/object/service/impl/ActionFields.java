package io.ontoaxis.object.service.impl;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;

/**
 * 针对当前已发布模型解析动作参数、默认值与状态条件。预览和提交复用相同的规范化逻辑。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ActionFields {

	private final Map<String, ObjectPropertyDTO> visible = new LinkedHashMap<>();

	private final ObjectTypeDefinitionDTO type;

	/**
	 * @param type 已核验归属和可见性的对象类型
	 */
	ActionFields(ObjectTypeDefinitionDTO type) {
		this.type = type;
		for (var field : type.properties())
			if (!"HIDDEN".equals(field.display()))
				visible.put(field.code(), field);
	}

	/**
	 * @return 实例读取允许投影的当前属性
	 */
	Set<String> codes() {
		return visible.keySet();
	}

	/**
	 * @param name 属性编码
	 * @param creating 是否允许初始化主键
	 * @return 此次动作可以修改的属性
	 */
	ObjectPropertyDTO writable(String name, boolean creating) {
		var field = visible.get(name);
		if (field == null || !"ACTION".equals(field.source()) || (!creating && type.identity().contains(name)))
			throw invalid("仅可写入可见、由动作维护的属性，已有主键不可修改");
		return field;
	}

	/**
	 * @param action 要发布或执行的动作
	 */
	void validate(ActionDefinitionDTO action) {
		boolean create = "CREATE".equals(action.effect());
		boolean edit = "EDIT".equals(action.effect());
		var parameters = action.parameters();
		if (new HashSet<>(parameters).size() != parameters.size()
				|| new HashSet<>(action.required()).size() != action.required().size()
				|| !parameters.containsAll(action.required())
				|| (!edit && !parameters.containsAll(action.defaults().keySet())))
			throw invalid("请检查重复参数、必填参数及默认值的归属");
		if (!create && !edit && !parameters.isEmpty())
			throw invalid("此类动作不接收属性参数");
		if (edit && parameters.isEmpty() && action.defaults().isEmpty())
			throw invalid("修改对象至少需要一个可编辑属性");
		if (create && (!type.datasetId().isEmpty() || !parameters.containsAll(type.identity())))
			throw invalid("人工创建需要选择独立对象类型并提供主键参数");
		if (create)
			for (var field : type.properties())
				if (field.required() && field.defaultValue().isBlank() && !parameters.contains(field.code()))
					throw invalid("创建参数未覆盖必填属性，请检查模型");
		for (var name : parameters)
			writable(name, create);
		for (var entry : action.defaults().entrySet()) {
			var field = writable(entry.getKey(), create);
			if (!parameters.contains(field.code()) && entry.getValue().isBlank())
				throw invalid("请填写映射的固定值");
			normalized(field, entry.getValue());
		}
		if (action.conditionField().isEmpty() && action.conditionValue().isEmpty())
			return;
		var condition = visible.get(action.conditionField());
		if (create || condition == null || action.conditionValue().isBlank())
			throw invalid("提交条件须指定已有对象的可见属性及预期值");
		normalized(condition, action.conditionValue());
	}

	/**
	 * @param action 包含当前状态约束的动作
	 * @param current 本次读取的实例属性
	 */
	void checkCondition(ActionDefinitionDTO action, Map<String, String> current) {
		if (!action.conditionField().isEmpty()
				&& !normalized(visible.get(action.conditionField()), action.conditionValue())
					.equals(current.get(action.conditionField())))
			throw new BusinessException(409, "ACTION_CONDITION", "对象当前状态不满足提交条件");
	}

	/**
	 * 生成写入补丁，缺省参数保留已有值，显式清空保存为空值以免同步恢复默认值。
	 * @param action 已验证的动作定义
	 * @param values 调用方输入
	 * @return 仅需写入的字段，以空值明确清除可选属性
	 */
	Map<String, String> patch(ActionDefinitionDTO action, Map<String, String> values) {
		if (!action.parameters().containsAll(values.keySet()))
			throw invalid("请求含有此动作未声明的属性");
		boolean create = "CREATE".equals(action.effect());
		var patch = new LinkedHashMap<String, String>();
		if (create)
			for (var field : type.properties())
				if (!field.defaultValue().isEmpty())
					patch.put(field.code(), normalized(field, field.defaultValue()));
		// 未暴露为参数的固定值只能由动作定义提供，不允许调用方覆盖。
		for (var entry : action.defaults().entrySet()) {
			if (!action.parameters().contains(entry.getKey()))
				patch.put(entry.getKey(), normalized(visible.get(entry.getKey()), entry.getValue()));
		}
		for (var name : action.parameters()) {
			var field = visible.get(name);
			String value = values.getOrDefault(name, action.defaults().get(name));
			if (value != null)
				patch.put(name, normalized(field, value));
			if ((action.required().contains(name) || create && field.required()) && patch.get(name) == null)
				throw PropertyValues.invalid(field, "请填写必填参数");
		}
		return patch;
	}

	/**
	 * @param field 可写属性
	 * @param value 外部值
	 * @return 类型安全的规范文本
	 */
	private String normalized(ObjectPropertyDTO field, String value) {
		if (value.indexOf(0) >= 0)
			throw PropertyValues.invalid(field, "不允许包含空字符");
		if (value.isBlank()) {
			if (field.required())
				throw PropertyValues.invalid(field, "必填属性不能为空");
			return null;
		}
		return PropertyValues.normalize(field, value);
	}

	private BusinessException invalid(String reason) {
		return new BusinessException(422, "ACTION_FIELDS", reason);
	}

}
