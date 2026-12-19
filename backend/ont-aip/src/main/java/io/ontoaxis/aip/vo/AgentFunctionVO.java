package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 已发布的助手函数。
 *
 * @param release 正式版本
 * @param enabled 是否允许函数调用
 * @param inputs 可覆盖的文本变量名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "指定发布版本的助手函数签名")
public record AgentFunctionVO(@Schema(description = "正式版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "是否允许函数调用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "可覆盖的文本变量名称", requiredMode = Schema.RequiredMode.REQUIRED) List<String> inputs) {
	/**
	 * @param item 业务签名
	 * @return 接口视图
	 */
	public static AgentFunctionVO from(AgentFunctionDTO item) {
		return new AgentFunctionVO(item.release(), item.enabled(), item.inputs());
	}
}
