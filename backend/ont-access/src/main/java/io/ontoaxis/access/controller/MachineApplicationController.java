package io.ontoaxis.access.controller;

import java.util.Set;

import jakarta.validation.Valid;

import io.ontoaxis.access.dto.CredentialDTO;
import io.ontoaxis.access.dto.MachineApplicationDTO;
import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.access.vo.CredentialScopeVO;
import io.ontoaxis.access.vo.CredentialVO;
import io.ontoaxis.access.vo.CredentialVersionVO;
import io.ontoaxis.access.vo.EnableMachineVO;
import io.ontoaxis.access.vo.MachineApplicationVO;
import io.ontoaxis.access.vo.MachineMcpVO;
import io.ontoaxis.access.vo.MachineMcpCallVO;
import io.ontoaxis.access.vo.MachineMcpSaveVO;
import io.ontoaxis.access.vo.MachineRoleVO;
import io.ontoaxis.access.vo.MachineClientOptionsVO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.authorization.DataScopeService;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 应用接入管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "machineApplication", description = "应用接入管理")
@RestController
@RequestMapping("/api/access/machine-application")

public class MachineApplicationController {

	private static final String READ_PERMISSION = "system:machine-application:read";

	private final DataScopeService dataScopeService;

	private final CredentialService credentialService;

	private final AuthorizationService authorizationService;

	private final MachineRoleProvider machineRoleProvider;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * 注入应用接入管理的依赖。
	 * @param dataScopeService 入口数据范围
	 * @param credentialService 凭据管理
	 * @param authorizationService 当前授权
	 * @param machineRoleProvider 业务角色
	 * @param identityPlatformDirectory 身份平台目录
	 */
	public MachineApplicationController(DataScopeService dataScopeService, CredentialService credentialService,
			AuthorizationService authorizationService, MachineRoleProvider machineRoleProvider,
			IdentityPlatformDirectory identityPlatformDirectory) {
		this.dataScopeService = dataScopeService;
		this.credentialService = credentialService;
		this.authorizationService = authorizationService;
		this.machineRoleProvider = machineRoleProvider;
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	/**
	 * 分页读取接入应用。
	 * @param pageRequest 分页参数
	 * @return 不含密钥的元数据
	 */
	@Operation(operationId = "machineApplicationList", summary = "查询接入应用。")
	@GetMapping("/list")
	@RequiresPermission(value = READ_PERMISSION, label = "查看接入应用")
	public PageResponse<CredentialVO> list(@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<CredentialDTO> page = this.credentialService.findMachineApplications(
				this.dataScopeService.getCurrentUserDataScope(READ_PERMISSION), pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(page.items().stream().map(CredentialVO::fromDTO).toList(), page.total(),
				pageRequest);
	}

	/**
	 * 从当前身份源按公开标识查找可登记客户端，已登记的标识不再提供。
	 * @param query 客户端标识关键字
	 * @param pageRequest 目录分页参数
	 * @return 过滤后的目录页
	 */
	@Operation(operationId = "machineApplicationClients", summary = "搜索可登记的 Keycloak 客户端标识。")
	@GetMapping("/clients")
	@RequiresPermission(value = "system:machine-application:create", label = "新增接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public DataResponse<MachineClientOptionsVO> clients(
			@Parameter(description = "Client ID 搜索词") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest pageRequest) {
		PageRequest.validateSearch(query, pageRequest.getPage(), pageRequest.getPageSize());
		String issuer = this.identityPlatformDirectory.issuer();
		if (!issuer.equals(this.authorizationService.currentAuthorization().identity().issuer()))
			throw new BusinessException(403, "INVALID_ISSUER", "身份源不匹配");
		var clients = this.identityPlatformDirectory.findMachineClients(query, pageRequest.getPage(),
				pageRequest.getPageSize());
		var available = this.credentialService.availableClients(issuer, clients.getContent());
		return DataResponse.success(new MachineClientOptionsVO(available, clients.hasNext()));
	}

	/**
	 * 可用普通角色及授权交集。
	 * @return 角色和允许范围
	 */
	@Operation(operationId = "machineApplicationRoles", summary = "读取接入应用可用角色和范围。")
	@GetMapping("/roles")
	@RequiresPermission(value = READ_PERMISSION, label = "查看接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public ListResponse<MachineRoleVO> roles() {
		Set<String> permissions = CredentialScopes.options(this.authorizationService.currentPermissions()).keySet();
		return ListResponse.success(this.machineRoleProvider.findMachineRoles(CredentialScopes.machineCodes())
			.stream()
			.map(role -> MachineRoleVO.fromDTO(role, permissions))
			.toList());
	}

	/**
	 * 按名称搜索可选负责人。
	 * @param query 用户名或姓名
	 * @param pageRequest 分页参数
	 * @return 目录候选
	 */
	@Operation(operationId = "machineApplicationOwners", summary = "从身份平台查询负责人。")
	@GetMapping("/owners")
	@RequiresPermission(value = READ_PERMISSION, label = "查看接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public PageResponse<DirectoryUser> owners(
			@Parameter(description = "搜索关键词") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<DirectoryUser> page = this.identityPlatformDirectory.findUsers(query, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(page.items(), page.total(), pageRequest);
	}

	/**
	 * 登记接入应用。
	 * @param command 应用资料
	 * @return 操作结果
	 */
	@Operation(operationId = "machineApplicationCreate", summary = "登记接入应用。")
	@PostMapping("/create")
	@RequiresPermission(value = "system:machine-application:create", label = "新增接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse create(@Valid @RequestBody MachineApplicationVO command) {
		saveApplication(null, command);
		return BaseResponse.success();
	}

	/**
	 * 编辑接入应用。
	 * @param id 应用标识
	 * @param command 应用资料
	 * @return 操作结果
	 */
	@Operation(operationId = "machineApplicationUpdate", summary = "编辑接入应用。")
	@PostMapping("/{id}/update")
	@RequiresPermission(value = "system:machine-application:update", label = "修改接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse update(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody MachineApplicationVO command) {
		saveApplication(id, command);
		return BaseResponse.success();
	}

	/**
	 * 启用接入应用。
	 * @param id 应用标识
	 * @param command 当前应用版本
	 * @return 操作结果
	 */
	@Operation(operationId = "machineApplicationEnable", summary = "启用接入应用。")
	@PostMapping("/{id}/enable")
	@RequiresPermission(value = "system:machine-application:update", label = "修改接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse enable(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody EnableMachineVO command) {
		this.credentialService.changeMachineState(this.authorizationService.currentAuthorization().identity(), id,
				command.version(), true, this.identityPlatformDirectory.getServiceAccountSubject(command.clientId()));
		return BaseResponse.success();
	}

	/**
	 * 停用接入应用。
	 * @param id 应用标识
	 * @param command 当前应用版本
	 * @return 操作结果
	 */
	@Operation(operationId = "machineApplicationDisable", summary = "停用接入应用。")
	@PostMapping("/{id}/disable")
	@RequiresPermission(value = "system:machine-application:update", label = "修改接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse disable(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody CredentialVersionVO command) {
		this.credentialService.changeMachineState(this.authorizationService.currentAuthorization().identity(), id,
				command.version(), false, null);
		return BaseResponse.success();
	}

	/**
	 * 使已签发的机器令牌失效。
	 * @param id 应用标识
	 * @param command 当前应用版本
	 * @return 操作结果
	 */
	@Operation(operationId = "machineApplicationInvalidate", summary = "使已签发的机器令牌失效。")
	@PostMapping("/{id}/invalidate")
	@RequiresPermission(value = "system:machine-application:update", label = "修改接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse invalidate(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody CredentialVersionVO command) {
		this.credentialService.invalidateMachineTokens(this.authorizationService.currentAuthorization().identity(), id,
				command.version());
		return BaseResponse.success();
	}

	/**
	 * @param id 接入应用标识
	 * @return 授权详情及最近调用摘要
	 */
	@Operation(operationId = "machineMcpDetail", summary = "查询机器应用 MCP 授权和调用记录。")
	@GetMapping("/{id}/mcp")
	@RequiresPermission(value = READ_PERMISSION, label = "查看接入应用")
	public DataResponse<MachineMcpVO> mcp(@Parameter(description = "应用标识", required = true) @PathVariable String id) {
		var data = credentialService.machineMcp(dataScopeService.getCurrentUserDataScope(READ_PERMISSION), id);
		var calls = data.calls()
			.stream()
			.map(item -> new MachineMcpCallVO(item.tool(), item.status(), item.durationMs(), item.createdAt()))
			.toList();
		return DataResponse
			.success(new MachineMcpVO(data.version(), data.tools(), data.resources(), data.availableTools(), calls));
	}

	/**
	 * @param id 接入应用标识
	 * @param command 工具和资源清单
	 * @return 操作结果
	 */
	@Operation(operationId = "machineMcpSave", summary = "修改机器应用 MCP 授权。")
	@PostMapping("/{id}/mcp/save")
	@RequiresPermission(value = "system:machine-application:update", label = "修改接入应用")
	@PreAuthorize("@roleManagementAuthorization.administrator()")
	public BaseResponse saveMcp(@Parameter(description = "应用标识", required = true) @PathVariable String id,
			@Valid @RequestBody MachineMcpSaveVO command) {
		credentialService.saveMachineMcp(authorizationService.currentAuthorization().identity(),
				dataScopeService.getCurrentUserDataScope(READ_PERMISSION), id, command.version(), command.tools(),
				command.resources());
		return BaseResponse.success();
	}

	/**
	 * 在写事务外实时校验客户端和负责人，再登记或修改应用。
	 * @param id 应用标识，新增时为空
	 * @param command 应用配置
	 */
	private void saveApplication(String id, MachineApplicationVO command) {
		EffectiveAuthorizationDTO current = this.authorizationService.currentAuthorization();
		if (!current.identity().issuer().equals(this.identityPlatformDirectory.issuer()))
			throw new BusinessException(403, "INVALID_ISSUER", "身份源不匹配");
		DirectoryUser owner = this.identityPlatformDirectory.getUser(command.ownerSubject());
		if (!owner.enabled())
			throw new BusinessException(400, "INACTIVE_OWNER", "请选择启用的负责人");
		String subject = this.identityPlatformDirectory.getServiceAccountSubject(command.clientId());
		this.credentialService.saveMachine(current.identity(), current.permissions(), id,
				new MachineApplicationDTO(command.name(), command.clientId(), subject, owner.id(),
						owner.displayName() == null || owner.displayName().isBlank() ? owner.username()
								: owner.displayName(),
						command.purpose(), command.roleId(), command.scopes(), command.version()));
	}

}
