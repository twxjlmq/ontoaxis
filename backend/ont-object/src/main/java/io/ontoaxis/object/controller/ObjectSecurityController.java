package io.ontoaxis.object.controller;

import jakarta.validation.Valid;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityPreviewDTO;
import io.ontoaxis.object.service.impl.ObjectSecurityService;
import io.ontoaxis.object.vo.ObjectSecurityPreviewRequestVO;
import io.ontoaxis.object.vo.ObjectSecurityPreviewVO;
import io.ontoaxis.object.vo.ObjectSecurityVO;
import io.ontoaxis.object.vo.ObjectSecurityWriteVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 负责人按当前类型版本维护访问策略，预览不返回对象值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/security")
@Tag(name = "objectSecurity", description = "对象数据权限与属性脱敏")
public class ObjectSecurityController {

	private final ObjectSecurityService objectSecurityService;

	private final AuthorizationService authorizationService;

	/** 使用入口已核验的功能权限和当前身份。 */
	public ObjectSecurityController(ObjectSecurityService objectSecurityService,
			AuthorizationService authorizationService) {
		this.objectSecurityService = objectSecurityService;
		this.authorizationService = authorizationService;
	}

	/** 读取本人的类型策略。 */
	@GetMapping("/{typeId}")
	@Operation(operationId = "objectSecurityDetail", summary = "读取对象安全策略及当前类型版本")
	@RequiresPermission(value = "object:type:security", label = "配置对象类型安全策略")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectSecurityVO> detail(@Parameter(description = "对象类型标识") @PathVariable String typeId) {
		ObjectSecurityDTO objectSecurity = objectSecurityService
			.detail(authorizationService.currentAuthorization().identity(), typeId);
		ObjectSecurityVO response = ObjectSecurityVO.from(objectSecurity);
		return DataResponse.success(response);
	}

	/** 类型与策略双版本校验后生效。 */
	@PostMapping("/{typeId}/save")
	@Operation(operationId = "objectSecuritySave", summary = "更新对象读取范围及属性脱敏规则")
	@RequiresPermission(value = "object:type:security", label = "配置对象类型安全策略")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectSecurityVO> save(@Parameter(description = "对象类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectSecurityWriteVO body) {
		ObjectSecurityDTO objectSecurity = objectSecurityService
			.save(authorizationService.currentAuthorization().identity(), typeId, body.toDTO());
		ObjectSecurityVO response = ObjectSecurityVO.from(objectSecurity);
		return DataResponse.success(response);
	}

	/** 检查草稿策略对指定主体的有效范围。 */
	@PostMapping("/{typeId}/preview")
	@Operation(operationId = "objectSecurityPreview", summary = "预览规则匹配及可读字段")
	@RequiresPermission(value = "object:type:security", label = "配置对象类型安全策略")
	@PermissionDependencies({ "object:type:read" })
	public DataResponse<ObjectSecurityPreviewVO> preview(@Parameter(description = "对象类型标识") @PathVariable String typeId,
			@Valid @RequestBody ObjectSecurityPreviewRequestVO body) {
		ObjectSecurityPreviewDTO objectSecurityPreviewResult = objectSecurityService.preview(
				authorizationService.currentAuthorization(), typeId, body.policy().toDTO(), body.subjectKind(),
				body.subject(), body.objectId());
		ObjectSecurityPreviewVO response = ObjectSecurityPreviewVO.from(objectSecurityPreviewResult);
		return DataResponse.success(response);
	}

}
