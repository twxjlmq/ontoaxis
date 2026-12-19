package io.ontoaxis.app.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 授权范围内的血缘节点。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "授权范围内的血缘节点")
public record LineageNodeVO(@Schema(description = "资源类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "展示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "资源版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "资源状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "可见的直接依赖", requiredMode = Schema.RequiredMode.REQUIRED) List<LineageInputVO> inputs,
		@Schema(description = "仅评估集节点提供的完整运行统计") LineageEvaluationVO evaluation,
		@Schema(description = "当前可见对象属性") List<String> properties,
		@Schema(description = "可产生订阅事件的动作，非实际调用") List<LineageInputVO> potentialTriggers) {
}
