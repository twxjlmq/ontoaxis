package io.ontoaxis.dataset.controller;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataset.dto.DatasetQualityDTO;
import io.ontoaxis.dataset.service.impl.DatasetQualityService;
import io.ontoaxis.dataset.vo.DatasetQualityRuleVO;
import io.ontoaxis.dataset.vo.DatasetQualityVO;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据集质量检查，只读写检查元数据，不发起来源读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/dataset/definition")
@Tag(name = "dataset", description = "数据集")
public class DatasetQualityController {

	private final CurrentIdentityProvider identities;

	private final DatasetQualityService quality;

	public DatasetQualityController(CurrentIdentityProvider identities, DatasetQualityService quality) {
		this.identities = identities;
		this.quality = quality;
	}

	/** 查询指定发布版本的规则和报告。 */
	@Operation(operationId = "datasetQuality", summary = "查看数据集质量检查")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@GetMapping("/{id}/quality")
	public DataResponse<DatasetQualityVO> detail(@Parameter(description = "数据集标识") @PathVariable String id,
			@Parameter(description = "发布版本") @RequestParam long revision) {
		DatasetQualityDTO datasetQualityResult = this.quality.detail(this.identities.getCurrentIdentity(), id,
				revision);
		DatasetQualityVO response = DatasetQualityVO.from(datasetQualityResult);
		return DataResponse.success(response);
	}

	/** 修改规则仅影响后续批次。 */
	@Operation(operationId = "datasetQualitySave", summary = "保存数据集质量检查规则")
	@RequiresPermission(value = "dataset:definition:publish", label = "编辑数据集元数据")
	@PermissionDependencies({ "dataset:definition:read" })
	@PostMapping("/{id}/quality")
	public DataResponse<DatasetQualityVO> save(@Parameter(description = "数据集标识") @PathVariable String id,
			@Valid @RequestBody DatasetQualityRuleVO rule) {
		DatasetQualityDTO datasetQuality = this.quality.save(this.identities.getCurrentIdentity(), id, rule.toDTO());
		DatasetQualityVO response = DatasetQualityVO.from(datasetQuality);
		return DataResponse.success(response);
	}

}
