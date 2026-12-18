package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;

/**
 * 保存前核对固定业务标识和已有属性契约。允许增加非必填属性和扩展枚举选项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
abstract class ObjectTypeCompatibilityUtils {

	private ObjectTypeCompatibilityUtils() {
	}

	/** 规则变化不能重解释已有对象身份，也不能使旧值失效。 */
	static void check(ObjectTypeDefinitionDTO previous, ObjectTypeDefinitionDTO next) {
		if (!previous.datasetId().equalsIgnoreCase(next.datasetId()))
			throw incompatible("不能替换承载主键的数据集，请在原数据集保存兼容版本");
		if ("ACTIVE".equals(previous.status()) && !previous.code().equals(next.code()))
			throw incompatible("活跃类型的 API 名称不可修改");
		if (!previous.identity().equals(next.identity()))
			throw incompatible("不能修改已生效的业务标识");
		for (ObjectPropertyDTO field : previous.properties()) {
			ObjectPropertyDTO replacement = next.properties()
				.stream()
				.filter(p -> p.code().equals(field.code()))
				.findFirst()
				.orElseThrow(() -> incompatible("不能移除已生效属性 " + field.code()));
			if (!field.type().equals(replacement.type()) || field.required() != replacement.required()
					|| !field.source().equals(replacement.source()) || !field.unit().equals(replacement.unit())
					|| !field.referenceTypeId().equals(replacement.referenceTypeId())
					|| field.scale() != replacement.scale() || field.precision() > replacement.precision()
					|| !replacement.options().containsAll(field.options()))
				throw incompatible("属性类型、约束、精度、单位或来源不兼容 " + field.code());
			if (previous.identity().contains(field.code()) && !field.field().equals(replacement.field()))
				throw incompatible("不能变更业务标识的字段映射 " + field.code());
		}
		for (ObjectPropertyDTO field : next.properties()) {
			if (field.required() && previous.properties().stream().noneMatch(p -> p.code().equals(field.code())))
				throw incompatible("新增必填属性需要先迁移旧值 " + field.code());
		}
	}

	private static BusinessException incompatible(String message) {
		return new BusinessException(409, "INCOMPATIBLE_OBJECT_TYPE", message);
	}

}
