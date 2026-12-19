package io.ontoaxis.object.controller;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.service.impl.ObjectLineageProvider;
import io.ontoaxis.object.vo.ObjectFieldImpactVO;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据集字段的下游属性影响。对象类型和数据集读取授权必须同时有效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/type")
@Tag(name = "objectType", description = "对象类型和逻辑数据集映射")
public class ObjectFieldImpactController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final ObjectLineageProvider objectLineageProvider;

	/**
	 * 使用当前会话身份查询已授权的类型映射。
	 * @param currentIdentityProvider 可信身份来源
	 * @param objectLineageProvider 对象类型的可见依赖
	 */
	public ObjectFieldImpactController(CurrentIdentityProvider currentIdentityProvider,
			ObjectLineageProvider objectLineageProvider) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.objectLineageProvider = objectLineageProvider;
	}

	/**
	 * 仅定位仍固定到指定发布版本的可见属性。
	 * @param datasetId 数据集 UUID
	 * @param revision 已发布的修订号，从一开始
	 * @return 字段与对象属性的直接映射，满五百条时结果可能被截断
	 * @throws io.ontoaxis.core.exception.BusinessException 标识或修订无效，或当前身份不能访问该版本
	 */
	@GetMapping("/field-impact")
	@Operation(operationId = "objectFieldImpact", summary = "查看数据集字段影响的对象属性")
	@RequiresPermission(value = "object:type:read", label = "查看对象类型")
	@PermissionDependencies({ "dataset:definition:read" })
	public ListResponse<ObjectFieldImpactVO> fieldImpact(
			@Parameter(description = "数据集标识") @RequestParam String datasetId,
			@Parameter(description = "固定发布版本") @RequestParam long revision) {
		return ListResponse.success(this.objectLineageProvider
			.fieldImpacts(this.currentIdentityProvider.getCurrentIdentity(), datasetId, revision)
			.stream()
			.map(ObjectFieldImpactVO::from)
			.toList());
	}

}
