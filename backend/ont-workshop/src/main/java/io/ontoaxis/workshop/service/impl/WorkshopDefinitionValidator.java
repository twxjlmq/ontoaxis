package io.ontoaxis.workshop.service.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.enums.WorkshopVariableKind;

/**
 * 应用内部结构和标识约束。草稿可暂缺外部依赖，发布时再由绑定服务复核。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
abstract class WorkshopDefinitionValidator {

	private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]+(?:[.][0-9]+)?");

	/**
	 * 静态校验，无实例状态。
	 */
	private WorkshopDefinitionValidator() {
	}

	/**
	 * @param definition 待保存或发布的定义
	 * @throws BusinessException 标识重复、结构超限或变量初值无效
	 */
	static void validate(WorkshopDefinitionDTO definition) {
		if (definition.variables().size() > 50 || definition.pages().isEmpty() || definition.pages().size() > 20)
			throw invalid("应用需包含 1 至 20 页，变量不能超过 50 个");
		Set<String> ids = new HashSet<>();
		for (WorkshopVariableDTO variable : definition.variables()) {
			register(ids, variable.id());
			validateVariable(variable);
		}
		int widgets = 0;
		for (WorkshopPageDTO page : definition.pages()) {
			register(ids, page.id());
			if (page.sections().size() > 20)
				throw invalid("每页最多可设置 20 个分区");
			for (WorkshopSectionDTO section : page.sections()) {
				register(ids, section.id());
				if (section.columns() < 1 || section.columns() > 4)
					throw invalid("每个分区支持 1 至 4 列");
				widgets += section.widgets().size();
				if (widgets > 100)
					throw invalid("应用组件总数不能超过 100 个");
				for (WorkshopWidgetDTO widget : section.widgets()) {
					register(ids, widget.id());
					if (new HashSet<>(widget.fields()).size() != widget.fields().size())
						throw invalid("组件字段不能重复");
				}
			}
		}
		new WorkshopInteractionValidator(definition).validate();
	}

	/**
	 * @param ids 本次校验已使用的标识
	 * @param id 需要校验的新标识
	 */
	private static void register(Set<String> ids, String id) {
		if (!ids.add(id))
			throw invalid("页面、分区、组件和变量的标识不能重复");
	}

	/**
	 * @param variable 初始值和对象集合类型不能混用
	 */
	private static void validateVariable(WorkshopVariableDTO variable) {
		if (WorkshopVariableKind.OBJECT_SET.name().equals(variable.kind())) {
			if (!variable.value().isEmpty())
				throw invalid("对象集合变量不能保存对象数据");
			return;
		}
		if (!variable.typeId().isEmpty())
			throw invalid("仅对象集合可以指定对象类型");
		String value = variable.value();
		if (value.isEmpty())
			return;
		if (WorkshopVariableKind.BOOLEAN.name().equals(variable.kind()) && !"true".equals(value)
				&& !"false".equals(value))
			throw invalid("布尔变量初始值必须为 true 或 false");
		if (WorkshopVariableKind.NUMBER.name().equals(variable.kind()) && !NUMBER.matcher(value).matches())
			throw invalid("数字变量初始值应为十进制数");
	}

	/**
	 * @param message 结构问题说明
	 * @return 不带原始配置的业务异常
	 */
	private static BusinessException invalid(String message) {
		return new BusinessException(422, "WORKSHOP_INVALID", message);
	}

}
