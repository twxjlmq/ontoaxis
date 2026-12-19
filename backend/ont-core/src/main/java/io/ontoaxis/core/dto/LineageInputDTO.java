package io.ontoaxis.core.dto;

import java.util.List;

/**
 * 业务定义中的上游资源引用。
 *
 * @param kind 资源类型
 * @param id 资源标识
 * @param version 消费的版本，零表示跟随当前
 * @param label 依赖用途
 * @param properties 直接引用的上游属性编码
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageInputDTO(String kind, String id, long version, String label, List<String> properties) {
	/** 仅能确认资源级引用时保留空属性。 */
	public LineageInputDTO(String kind, String id, long version, String label) {
		this(kind, id, version, label, List.of());
	}

	/** 引用事实在组装后不可变。 */
	public LineageInputDTO {
		properties = List.copyOf(properties);
	}
}
