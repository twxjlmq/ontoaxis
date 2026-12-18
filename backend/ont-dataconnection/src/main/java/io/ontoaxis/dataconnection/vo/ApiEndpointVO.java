package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接口配置及最近同步状态。
 *
 * @param id 接口标识
 * @param name 接口名称
 * @param method GET 或 POST
 * @param path 来源地址下的相对路径，空串表示来源本身
 * @param rules 请求参数和提取规则
 * @param enabled 是否启用
 * @param version 接口配置版本
 * @param updatedAt 最后一次配置修改时间
 * @param updater 修改人
 * @param syncedAt 最近成功同步时间，未同步为空
 * @param recordCount 最近同步记录数
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接口配置及最近同步状态")
public record ApiEndpointVO(@Schema(description = "接口标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "接口名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "GET 或 POST", requiredMode = Schema.RequiredMode.REQUIRED) String method,
		@Schema(description = "来源地址下的相对路径，空串表示来源本身", requiredMode = Schema.RequiredMode.REQUIRED) String path,
		@Schema(description = "请求参数和提取规则", requiredMode = Schema.RequiredMode.REQUIRED) ApiEndpointRulesVO rules,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "接口配置版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "最后一次配置修改时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(description = "修改人", requiredMode = Schema.RequiredMode.REQUIRED) String updater,
		@Schema(description = "最近成功同步时间，未同步为空", nullable = true) Instant syncedAt,
		@Schema(description = "最近同步记录数", requiredMode = Schema.RequiredMode.REQUIRED) int recordCount,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * 仅投影配置与运行摘要。
	 * @param item 当前接口
	 * @return 页面数据
	 */
	public static ApiEndpointVO fromDTO(ApiEndpointDTO item) {
		var rules = item.rules();
		return new ApiEndpointVO(item.id(), item.name(), item.method(), item.path(),
				new ApiEndpointRulesVO(rules.query(), rules.body(), rules.recordsPath(), rules.fields(),
						ApiEndpointPaginationVO.fromDTO(rules.pagination())),
				item.enabled(), item.version(), item.updatedAt(), item.updater(), item.syncedAt(), item.recordCount(),
				item.audit());
	}
}
