package io.ontoaxis.basic.controller;

import jakarta.validation.Valid;

import io.ontoaxis.basic.service.IdentityAccessService;
import io.ontoaxis.basic.vo.ProfileVO;
import io.ontoaxis.basic.vo.SaveTimeZoneVO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人资料与偏好。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "profile", description = "个人资料与偏好")
@RestController
@RequestMapping("/api/system/profile")
@PreAuthorize("isAuthenticated()")
public class ProfileController {

	private final IdentityAccessService identityAccessService;

	private final CurrentIdentityProvider currentIdentityProvider;

	/**
	 * 注入个人资料与偏好的依赖。
	 * @param identityAccessService 个人偏好
	 * @param currentIdentityProvider 当前已验证身份
	 */
	public ProfileController(IdentityAccessService identityAccessService,
			CurrentIdentityProvider currentIdentityProvider) {
		this.identityAccessService = identityAccessService;
		this.currentIdentityProvider = currentIdentityProvider;
	}

	/**
	 * 读取当前会话身份与个人偏好。
	 * @return 本人资料
	 */
	@GetMapping
	@Operation(operationId = "currentProfile", summary = "读取本人资料与偏好")
	public DataResponse<ProfileVO> profile() {
		AuthenticatedIdentity identity = this.currentIdentityProvider.getCurrentIdentity();
		return DataResponse.success(
				new ProfileVO(identity.issuer(), identity.subject(), this.identityAccessService.timeZone(identity)));
	}

	/**
	 * 仅修改本人时区。
	 * @param request 时区设置
	 * @return 保存结果
	 */
	@PostMapping("/time-zone")
	@Operation(operationId = "saveProfileTimeZone", summary = "保存本人时区")
	public BaseResponse saveTimeZone(@Valid @RequestBody SaveTimeZoneVO request) {
		this.identityAccessService.saveTimeZone(this.currentIdentityProvider.getCurrentIdentity(), request.timeZone());
		return BaseResponse.success();
	}

}
