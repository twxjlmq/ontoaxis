package io.ontoaxis.access.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 只返回未登记的公开客户端标识，不暴露 Keycloak 内部配置。
 *
 * @param clientIds 当前目录页可选的 Client ID
 * @param hasMore 是否还有下一页原始目录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接入应用客户端候选")
public record MachineClientOptionsVO(
		@Schema(description = "可选客户端标识", requiredMode = Schema.RequiredMode.REQUIRED) List<String> clientIds,
		@Schema(description = "是否还有下一页目录", requiredMode = Schema.RequiredMode.REQUIRED) boolean hasMore) {

}
