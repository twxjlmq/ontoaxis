package io.ontoaxis.object.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.object.dto.ObjectMappingPreviewDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeDetailDTO;
import io.ontoaxis.object.service.impl.ObjectTypeService;
import io.ontoaxis.object.vo.ObjectMappingPreviewVO;
import io.ontoaxis.object.vo.ObjectTypeDetailVO;
import io.ontoaxis.object.vo.ObjectTypeWriteVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 无数据来源类型的入口。没有来源查询权限也能建模，绑定字段和读取样例须走带依赖权限的入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/object/type/standalone")
@Tag(name = "objectType", description = "对象类型和逻辑数据集映射")
public class StandaloneObjectTypeController {

	private final CurrentIdentityProvider identities;

	private final ObjectTypeService types;

	public StandaloneObjectTypeController(CurrentIdentityProvider identities, ObjectTypeService types) {
		this.identities = identities;
		this.types = types;
	}

	private ObjectTypeDefinitionDTO unbound(ObjectTypeWriteVO request) {
		var definition = request.definition();
		if (!definition.datasetId().isEmpty() || definition.revision() != 0
				|| definition.properties().stream().anyMatch(p -> "DATASET".equals(p.source()) || !p.field().isEmpty()))
			throw new BusinessException(422, "SOURCE_NOT_ALLOWED", "此入口仅支持无数据来源的对象类型");
		return definition.toDTO();
	}

	/** 保存不依赖数据集的类型。 */
	@PostMapping("/create")
	@Operation(operationId = "standaloneTypeCreate", summary = "创建无数据来源的对象类型")
	@RequiresPermission(value = "object:type:create", label = "创建对象类型")
	public DataResponse<ObjectTypeDetailVO> create(@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectTypeDetailDTO objectTypeDetail = this.types.create(this.identities.getCurrentIdentity(), body.version(),
				unbound(body));
		ObjectTypeDetailVO response = ObjectTypeDetailVO.from(objectTypeDetail);
		return DataResponse.success(response);
	}

	/** 更新不依赖数据集的类型。 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "standaloneTypeUpdate", summary = "修改无数据来源的对象类型")
	@RequiresPermission(value = "object:type:update", label = "修改对象类型")
	public DataResponse<ObjectTypeDetailVO> update(@Parameter(description = "对象类型标识") @PathVariable String id,
			@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectTypeDetailDTO objectTypeDetail = this.types.updateStandalone(this.identities.getCurrentIdentity(), id,
				body.version(), unbound(body));
		ObjectTypeDetailVO response = ObjectTypeDetailVO.from(objectTypeDetail);
		return DataResponse.success(response);
	}

	/** 仅生成属性定义和展示模式，不读取数据。 */
	@PostMapping("/preview")
	@Operation(operationId = "standaloneTypePreview", summary = "预览无数据来源的对象类型")
	@RequiresPermission(value = "object:type:execute", label = "预览对象映射")
	public DataResponse<ObjectMappingPreviewVO> preview(@Valid @RequestBody ObjectTypeWriteVO body) {
		ObjectMappingPreviewDTO objectMappingPreview = this.types.preview(this.identities.getCurrentIdentity(),
				unbound(body));
		ObjectMappingPreviewVO response = ObjectMappingPreviewVO.from(objectMappingPreview);
		return DataResponse.success(response);
	}

}
