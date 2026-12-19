package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 保存当前的关系图查询和显示选项。
 *
 * @param name 视图名称
 * @param query 有界关联查询
 * @param table 是否展示为表格
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存图分析视图")
public record GraphViewSaveVO(
		@NotBlank @Size(max = 80) @Schema(description = "视图名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Valid @Schema(description = "关系查询条件", requiredMode = Schema.RequiredMode.REQUIRED) GraphQueryVO query,
		@NotNull @Schema(description = "是否展示为表格", requiredMode = Schema.RequiredMode.REQUIRED) Boolean table) {

	/**
	 * @param key 非预期字段
	 * @param value 请求中附加的内容
	 */
	@JsonAnySetter
	void reject(String key, Object value) {
		throw new IllegalArgumentException("只允许保存视图名称、查询条件和展示方式");
	}
}
