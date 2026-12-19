package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.ChatCitationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 生效知识依据。
 *
 * @param id 词条标识
 * @param release 发布序号
 * @param title 标题
 * @param source 来源摘要
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "生效知识依据")
public record ChatCitationVO(@Schema(description = "词条标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "来源摘要", requiredMode = Schema.RequiredMode.REQUIRED) String source) {

	/**
	 * @param item 服务返回的生效知识依据
	 * @return 接口视图
	 */
	public static ChatCitationVO from(ChatCitationDTO item) {
		return new ChatCitationVO(item.id(), item.release(), item.title(), item.source());
	}
}
