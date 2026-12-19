package io.ontoaxis.core.dto;

import java.util.List;

/**
 * 由所属模块筛选后提供的依赖事实。
 *
 * @param kind 资源类型
 * @param id 资源标识
 * @param name 展示名称
 * @param version 可见版本
 * @param status 当前状态
 * @param inputs 消费的资源及版本
 * @param evaluation 仅评估集节点携带可见的运行摘要
 * @param properties 当前主体可见的对象属性
 * @param event 对象事件声明编码
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageNodeDTO(String kind, String id, String name, long version, String status,
		List<LineageInputDTO> inputs, LineageEvaluationDTO evaluation, List<String> properties, LineageEventDTO event) {
	/** 未声明事件的普通资源。 */
	public LineageNodeDTO(String kind, String id, String name, long version, String status,
			List<LineageInputDTO> inputs, LineageEvaluationDTO evaluation, List<String> properties) {
		this(kind, id, name, version, status, inputs, evaluation, properties, null);
	}

	/**
	 * @param metadata 当前资源的对象事件
	 * @return 带事件说明的不可变资源
	 */
	public LineageNodeDTO withEvent(LineageEventDTO metadata) {
		return new LineageNodeDTO(kind, id, name, version, status, inputs, evaluation, properties, metadata);
	}

	/** 评估集不公开对象字段。 */
	public LineageNodeDTO(String kind, String id, String name, long version, String status,
			List<LineageInputDTO> inputs, LineageEvaluationDTO evaluation) {
		this(kind, id, name, version, status, inputs, evaluation, List.of());
	}

	/** 非评估资源只有状态和依赖。 */
	public LineageNodeDTO(String kind, String id, String name, long version, String status,
			List<LineageInputDTO> inputs) {
		this(kind, id, name, version, status, inputs, null);
	}

	/** 固定本次读取的依赖。 */
	public LineageNodeDTO {
		inputs = List.copyOf(inputs);
		properties = List.copyOf(properties);
	}
}
