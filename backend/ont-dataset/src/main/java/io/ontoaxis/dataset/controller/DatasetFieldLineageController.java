package io.ontoaxis.dataset.controller;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataset.service.impl.DatasetFieldLineageService;
import io.ontoaxis.dataset.vo.DatasetFieldLineageVO;
import io.ontoaxis.web.web.ListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 查询固定数据集修订的字段来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/dataset/definition")
@Tag(name = "DatasetFieldLineage", description = "数据集字段血缘")
public class DatasetFieldLineageController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final DatasetFieldLineageService datasetFieldLineageService;

	/**
	 * 使用可信身份追溯当前负责人有权读取的发布版本。
	 * @param currentIdentityProvider 当前负责人
	 * @param datasetFieldLineageService 字段依赖
	 */
	public DatasetFieldLineageController(CurrentIdentityProvider currentIdentityProvider,
			DatasetFieldLineageService datasetFieldLineageService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.datasetFieldLineageService = datasetFieldLineageService;
	}

	/**
	 * 追溯部署时固定的输出节点，保留每列的来源完整性标记。
	 * @param id 数据集 UUID
	 * @param revision 已发布的修订号，从一开始
	 * @return 选定版本的字段值来源
	 * @throws io.ontoaxis.core.exception.BusinessException 发布版本无效或依赖不可访问
	 */
	@GetMapping("/{id}/field-lineage")
	@Operation(operationId = "datasetFieldLineage", summary = "追溯数据集字段来源")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@PermissionDependencies({ "pipeline:flow:read", "dataconnection:data-source:read" })
	public ListResponse<DatasetFieldLineageVO> trace(@Parameter(description = "数据集标识") @PathVariable String id,
			@Parameter(description = "数据集固定修订") @RequestParam long revision) {
		return ListResponse.success(
				this.datasetFieldLineageService.trace(this.currentIdentityProvider.getCurrentIdentity(), id, revision)
					.stream()
					.map(DatasetFieldLineageVO::from)
					.toList());
	}

}
