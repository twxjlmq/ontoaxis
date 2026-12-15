package io.ontoaxis.access.controller;

import jakarta.validation.Valid;

import io.ontoaxis.access.dto.CredentialDTO;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.access.vo.CreateTokenVO;
import io.ontoaxis.access.vo.CredentialScopeVO;
import io.ontoaxis.access.vo.CredentialVO;
import io.ontoaxis.access.vo.CredentialVersionVO;
import io.ontoaxis.access.vo.IssuedTokenVO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人令牌管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "personalToken", description = "个人令牌管理")
@RestController
@RequestMapping("/api/access/personal-token")
@PreAuthorize("isAuthenticated()")
public class PersonalTokenController {

	private final CredentialService credentialService;

	private final AuthorizationService authorizationService;

	/**
	 * 注入个人令牌管理的依赖。
	 * @param credentialService 凭据管理
	 * @param authorizationService 当前授权
	 */
	public PersonalTokenController(CredentialService credentialService, AuthorizationService authorizationService) {
		this.credentialService = credentialService;
		this.authorizationService = authorizationService;
	}

	/**
	 * 分页读取本人的个人令牌。
	 * @param pageRequest 分页参数
	 * @return 不含密钥的元数据
	 */
	@Operation(operationId = "personalTokenList", summary = "查询个人令牌。")
	@GetMapping("/list")

	public PageResponse<CredentialVO> list(@Valid @ModelAttribute PageRequest pageRequest) {
		AccessPage<CredentialDTO> page = this.credentialService.findCredentials(
				this.authorizationService.currentAuthorization().identity(), false, pageRequest.getPage(),
				pageRequest.getPageSize());
		return PageResponse.success(page.items().stream().map(CredentialVO::fromDTO).toList(), page.total(),
				pageRequest);
	}

	/**
	 * 读取可申请范围。
	 * @return 可选的权限
	 */
	@Operation(operationId = "personalTokenScopes", summary = "读取本人可申请的访问范围。")
	@GetMapping("/scopes")
	public ListResponse<CredentialScopeVO> scopes() {
		return ListResponse.success(CredentialScopeVO.options(this.authorizationService.currentPermissions()));
	}

	/**
	 * 签发个人令牌。
	 * @param command 有效期与范围
	 * @return 一次性明文
	 */
	@Operation(operationId = "personalTokenCreate", summary = "创建个人令牌，明文仅返回一次。")
	@PostMapping("/create")
	public DataResponse<IssuedTokenVO> create(@Valid @RequestBody CreateTokenVO command) {
		EffectiveAuthorizationDTO current = this.authorizationService.currentAuthorization();
		return DataResponse.success(new IssuedTokenVO(this.credentialService
			.createToken(current.identity(), current.permissions(), command.name(), command.scopes(), command.days())
			.token()));
	}

	/**
	 * 轮换个人令牌。
	 * @param id 原令牌标识
	 * @param command 原版本
	 * @return 新令牌的一次性明文
	 */
	@Operation(operationId = "personalTokenRotate", summary = "轮换本人的个人令牌。")
	@PostMapping("/{id}/rotate")
	public DataResponse<IssuedTokenVO> rotate(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody CredentialVersionVO command) {
		EffectiveAuthorizationDTO current = this.authorizationService.currentAuthorization();
		return DataResponse.success(new IssuedTokenVO(
				this.credentialService.rotateToken(current.identity(), current.permissions(), id, command.version())
					.token()));
	}

	/**
	 * 撤销本人的个人令牌。
	 * @param id 令牌标识
	 * @param command 当前版本
	 * @return 撤销结果
	 */
	@Operation(operationId = "personalTokenRevoke", summary = "撤销本人的个人令牌。")
	@PostMapping("/{id}/revoke")
	public BaseResponse revoke(@Parameter(description = "凭据标识", required = true) @PathVariable String id,
			@Valid @RequestBody CredentialVersionVO command) {
		this.credentialService.revokeToken(this.authorizationService.currentAuthorization().identity(), id,
				command.version());
		return BaseResponse.success();
	}

}
