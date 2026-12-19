package io.ontoaxis.llm.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 设计器只获取已启用的模型标识，不暴露管理详情。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "模型选项")
public record ModelChoiceVO(@Schema(description = "提供商标识") String id, @Schema(description = "提供商名称") String name,
		@Schema(description = "模型标识列表") List<String> models, @Schema(description = "配置版本") long version) {
}
