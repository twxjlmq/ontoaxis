package io.ontoaxis.aip.vo;

import java.util.Map;
import java.util.stream.Collectors;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.vo.ObjectQueryVO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户显式运行已发布函数。对象类型由函数签名确定，模型和请求都不能指定执行身份。
 *
 * @param release 发布序号
 * @param inputs 普通参数
 * @param objectSets 集合参数和对象检索条件
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "在会话中运行已发布函数")
public record ChatFunctionVO(
		@Positive @Schema(description = "固定发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@NotNull @Size(max = 24) @Schema(description = "普通参数",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(
						max = 8192) String> inputs,
		@NotNull @Size(max = 24) @Schema(description = "集合参数条件，作用于完整结果",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(
						max = 64) String, @NotNull @Valid ObjectQueryVO> objectSets) {

	/**
	 * @return 逐参数校验后的查询条件
	 */
	public Map<String, ObjectQueryDTO> queries() {
		return objectSets.entrySet()
			.stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, item -> item.getValue().toDTO()));
	}

	/**
	 * @param key 未声明字段
	 * @param value 未知输入
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数工具包含未声明的字段");
	}

	@Override
	public String toString() {
		return "ChatFunctionVO[redacted]";
	}
}
