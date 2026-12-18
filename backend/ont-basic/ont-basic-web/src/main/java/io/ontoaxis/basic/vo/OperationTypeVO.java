package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提供统一操作类型目录的不可变配置快照。
 *
 * @param id 稳定类型标识
 * @param code 不可变语义编码
 * @param name 展示名称
 * @param description 非空说明，可为空字符串
 * @param builtin 内置类型不可删除
 * @param enabled 是否允许新增引用
 * @param sortOrder 排序值
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提供统一操作类型目录的不可变配置快照。")
public record OperationTypeVO(@Schema(description = "稳定类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "不可变语义编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "展示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "非空说明，可为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "内置类型不可删除", requiredMode = Schema.RequiredMode.REQUIRED) boolean builtin,
		@Schema(description = "是否允许新增引用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "排序值", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {

	/**
	 * 从持久化模型提取接口展示字段。
	 * @param model 已读取的业务数据
	 * @return 不暴露持久化类型的接口视图
	 */
	public static OperationTypeVO fromDTO(OperationTypeDTO model) {
		return new OperationTypeVO(model.id(), model.code(), model.name(), model.description(), model.builtin(),
				model.enabled(), model.sortOrder(), model.audit());
	}
}
