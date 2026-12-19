package io.ontoaxis.dataconnection.controller;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.SourceSyncPlanDTO;
import io.ontoaxis.dataconnection.service.impl.SourceSyncPlanService;
import io.ontoaxis.dataconnection.vo.SaveSourceSyncPlanVO;
import io.ontoaxis.dataconnection.vo.SourceSyncPlanVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * 在线文档及 GET 接口的定时同步计划入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/dataconnection/data-source/{id}/sync-plan")
@Tag(name = "sourceSyncPlan", description = "远程来源定时同步")
public class SourceSyncPlanController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final SourceSyncPlanService sourceSyncPlanService;

	/**
	 * 使用登录身份管理来源同步计划。
	 * @param currentIdentityProvider 当前用户身份
	 * @param sourceSyncPlanService 计划管理服务
	 */
	public SourceSyncPlanController(CurrentIdentityProvider currentIdentityProvider,
			SourceSyncPlanService sourceSyncPlanService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.sourceSyncPlanService = sourceSyncPlanService;
	}

	/**
	 * 读取定时同步配置和上次触发结果。
	 * @param id 来源标识
	 * @param endpointId 接口标识，在线文档为空
	 * @param endpointVersion 接口配置版本，在线文档为零
	 * @return 当前计划及执行结果
	 */
	@GetMapping
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	@Operation(operationId = "sourceSyncPlan", summary = "查看定时同步计划")
	public DataResponse<SourceSyncPlanVO> getSourceSyncPlan(@Parameter(description = "数据源标识") @PathVariable String id,
			@Parameter(description = "接口标识") @RequestParam(required = false) String endpointId,
			@Parameter(description = "接口当前版本") @RequestParam(defaultValue = "0") long endpointVersion) {
		SourceSyncPlanDTO sourceSyncPlanResult = sourceSyncPlanService
			.getSourceSyncPlan(currentIdentityProvider.getCurrentIdentity(), id, endpointId, endpointVersion);
		SourceSyncPlanVO response = SourceSyncPlanVO.fromDTO(sourceSyncPlanResult);
		return DataResponse.success(response);
	}

	/**
	 * 保存间隔时重新确认输入。
	 * @param id 来源标识
	 * @param body 提交的计划与版本信息
	 * @return 保存后的计划及下次执行时间
	 */
	@PostMapping
	@RequiresPermission(value = "dataconnection:data-source:execute", label = "预览与同步来源数据")
	@Operation(operationId = "saveSourceSyncPlan", summary = "保存或停用定时同步计划")
	public DataResponse<SourceSyncPlanVO> save(@Parameter(description = "数据源标识") @PathVariable String id,
			@Valid @RequestBody SaveSourceSyncPlanVO body) {
		SourceSyncPlanDTO sourceSyncPlan = sourceSyncPlanService.configure(currentIdentityProvider.getCurrentIdentity(),
				id, body.endpointId(), body.sourceVersion(), body.endpointVersion(), body.version(),
				body.intervalMinutes(), body.enabled());
		SourceSyncPlanVO response = SourceSyncPlanVO.fromDTO(sourceSyncPlan);
		return DataResponse.success(response);
	}

}
