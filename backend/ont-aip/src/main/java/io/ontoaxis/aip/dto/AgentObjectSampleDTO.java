package io.ontoaxis.aip.dto;

import java.util.List;
import java.util.Map;

import io.ontoaxis.object.dto.ObjectQueryDTO;

/**
 * 单轮内用于重新核验可见范围的对象取样。仅 modelData 可以进入模型上下文。
 *
 * @param kind 工具或集合
 * @param name 检索来源名称
 * @param typeId 对象类型
 * @param query 受限查询
 * @param selected 本轮选定的属性
 * @param modelData 总数和选定的可见属性
 * @param citations 可供本人查看的引用
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentObjectSampleDTO(String kind, String name, String typeId, ObjectQueryDTO query, List<String> selected,
		Map<String, Object> modelData, List<AgentObjectCitationDTO> citations) {
	@Override
	public String toString() {
		return "AgentObjectSampleDTO[redacted]";
	}
}
