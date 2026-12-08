package io.ontoaxis.system.controller;

import jakarta.validation.Valid;

import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;
import io.ontoaxis.system.capability.RolePermissions;
import io.ontoaxis.system.model.IdentityModel;
import io.ontoaxis.system.service.IdentityDirectoryService;
import io.ontoaxis.system.vo.IdentityVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 适配已登记外部身份目录的查询的HTTP请求，响应禁止缓存。
 * <p>
 * 入口拦截负责授权，业务事务由{@link IdentityDirectoryService}负责，本控制器仅处理该资源的协议适配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "identityDirectory", description = "适配已登记外部身份目录的查询的HTTP请求，响应禁止缓存。")
@RestController
@RequestMapping("/api/system/identity")
public class IdentityDirectoryController {

	private final IdentityDirectoryService identityDirectoryService;

	/**
	 * 创建已登记外部身份目录的查询控制器。
	 * @param identityDirectoryService 对应的业务服务
	 */
	public IdentityDirectoryController(IdentityDirectoryService identityDirectoryService) {
		this.identityDirectoryService = identityDirectoryService;
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 主体标识或用户名搜索词
	 * @param pageRequest 统一分页参数及默认值
	 * @return 用例执行结果
	 */
	@Operation(operationId = "identityDirectoryList", summary = "执行身份目录查询用例。")
	@GetMapping("/list")
	@RequiresPermission(value = RolePermissions.MEMBERS_PERMISSION, label = "管理角色成员")
	public PageResponse<IdentityVO> list(@Parameter(description = "搜索关键词") @RequestParam(defaultValue = "") String q,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<IdentityModel> result = this.identityDirectoryService.findIdentities(q, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(result.items().stream().map(IdentityVO::fromModel).toList(), result.total(),
				pageRequest);
	}

}
