package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.dto.DirectoryDetailDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.service.IdentityAccessService;
import io.ontoaxis.basic.vo.DirectoryAccessVO;
import io.ontoaxis.basic.vo.DirectoryDetailVO;
import io.ontoaxis.basic.vo.DirectoryGrantVO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户与组织目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "directory", description = "用户与组织目录")
@RestController
@RequestMapping("/api/system/identity-platform/directory")

public class DirectoryController {

	private final IdentityAccessService identityAccessService;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final AuthorizationMetadataContext authorizationMetadataContext;

	/**
	 * 注入用户与组织目录的依赖。
	 * @param identityAccessService 本地访问服务
	 * @param identityPlatformDirectory 实时身份平台
	 * @param authorizationMetadataContext 授权元数据
	 */
	public DirectoryController(IdentityAccessService identityAccessService,
			IdentityPlatformDirectory identityPlatformDirectory,
			AuthorizationMetadataContext authorizationMetadataContext) {
		this.identityAccessService = identityAccessService;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationMetadataContext = authorizationMetadataContext;
	}

	/**
	 * 查看身份及角色来源。
	 * @param subject 身份标识
	 * @return 当前目录详情
	 */
	@GetMapping("/detail")
	@Operation(operationId = "directoryDetail", summary = "查看用户和角色来源")
	@RequiresPermission(value = "system:directory:read", label = "查看用户目录")
	public DataResponse<DirectoryDetailVO> detail(@Parameter(description = "主体标识") @RequestParam String subject) {
		DirectoryDetailDTO data = this.identityAccessService.detail(subject);
		return DataResponse.success(new DirectoryDetailVO(data.issuer(), data.user(), data.departments(),
				data.grants()
					.stream()
					.map(grant -> new DirectoryGrantVO(grant.name(), grant.direct(), grant.groupId()))
					.toList(),
				data.suspended(), data.version()));
	}

	/**
	 * 核实目录用户后切换本地访问状态。
	 * @param request 访问变更
	 * @return 更新结果
	 */
	@PostMapping("/access")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	@RequiresPermission(value = "system:directory:update", label = "调整本地访问")
	@Operation(operationId = "directoryAccess", summary = "暂停或恢复用户的本枢访问")
	public BaseResponse changeAccess(@Valid @RequestBody DirectoryAccessVO request) {
		DirectoryUser user = this.identityPlatformDirectory.getUser(request.subject());
		AuthenticatedIdentity target = new AuthenticatedIdentity(this.identityPlatformDirectory.issuer(), user.id(),
				user.username(), user.displayName());
		this.identityAccessService.changeAccess(target, request.suspended(), request.version(),
				WriteMetadataDTO.fromAuthorization(this.authorizationMetadataContext.requireCurrent()));
		return BaseResponse.success();
	}

}
