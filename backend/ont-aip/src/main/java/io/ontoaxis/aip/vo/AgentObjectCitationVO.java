package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AgentObjectCitationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 助手实际检索到的对象，打开详情时按当前用户重新查询。
 *
 * @param typeId 对象类型标识
 * @param id 可见实例标识
 * @param title 可见实例标题
 * @param kind 来源类别
 * @param name 工具或集合变量名
 * @param total 本次查询匹配的可见对象总数
 * @param targets 允许该引用回写的目标集合变量名
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本轮检索到的对象引用，每次检索最多展示前五个对象")
public record AgentObjectCitationVO(
		@Schema(description = "对象类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "实例标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "可见标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "对象工具 OBJECT 或集合变量 OBJECT_SET", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "工具或集合变量名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "本次匹配的可见对象总数", requiredMode = Schema.RequiredMode.REQUIRED) Long total,
		@Schema(description = "允许点击引用回写的集合变量名") List<String> targets) {

	/**
	 * 未声明引用回写的对象。
	 * @param typeId 对象类型标识
	 * @param id 可见实例标识
	 * @param title 可见实例标题
	 * @param kind 来源类别
	 * @param name 工具或集合变量名
	 * @param total 本次查询匹配的可见对象总数
	 */
	public AgentObjectCitationVO(String typeId, String id, String title, String kind, String name, Long total) {
		this(typeId, id, title, kind, name, total, List.of());
	}

	/**
	 * @param citation 复核后的对象引用
	 * @return 当前用户可查看的对象链接信息
	 */
	public static AgentObjectCitationVO from(AgentObjectCitationDTO citation) {
		return new AgentObjectCitationVO(citation.typeId(), citation.id(), citation.title(), citation.kind(),
				citation.name(), citation.total(), citation.targets());
	}

	@Override
	public String toString() {
		return "AgentObjectCitationVO[redacted]";
	}
}
