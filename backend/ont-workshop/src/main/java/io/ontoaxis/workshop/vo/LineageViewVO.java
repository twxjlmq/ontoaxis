package io.ontoaxis.workshop.vo;

import java.time.Instant;
import io.ontoaxis.workshop.dto.LineageLayoutDTO;
import io.ontoaxis.workshop.dto.LineageViewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前授权范围内的个人或共享画面。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageViewVO(@Schema(description = "画面标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "视图名称", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "重新授权后的画面") LineageLayoutDTO layout,
		@Schema(description = "归本人所有", requiredMode = Schema.RequiredMode.REQUIRED) boolean owned,
		@Schema(description = "同身份域只读接收人", requiredMode = Schema.RequiredMode.REQUIRED) String recipient,
		@Schema(description = "保存时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(description = "保存人", requiredMode = Schema.RequiredMode.REQUIRED) String creator) {
	/**
	 * @param row 过滤后的画面
	 * @return 可展示内容
	 */
	public static LineageViewVO from(LineageViewDTO row) {
		return new LineageViewVO(row.id(), row.version(), row.title(), row.layout(), row.owned(), row.recipient(),
				row.createdAt(), row.creator());
	}
}
