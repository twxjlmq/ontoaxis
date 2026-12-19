package io.ontoaxis.llm.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 预设服务商的非敏感默认值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "服务商模板")
public record ModelPresetVO(@Schema(description = "模板标识") String id, @Schema(description = "名称") String name,
		@Schema(description = "模型接口地址") String endpoint, @Schema(description = "候选模型") List<String> models) {
}
