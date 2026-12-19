package io.ontoaxis.dataset.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataset.dto.DatasetPreviewDTO;
import io.ontoaxis.dataset.dto.DatasetPublishDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.service.impl.DatasetCatalogService;
import io.ontoaxis.dataset.service.impl.DefaultDatasetService;
import io.ontoaxis.dataset.vo.DatasetChangeVO;
import io.ontoaxis.dataset.vo.DatasetDeployVO;
import io.ontoaxis.dataset.vo.DatasetDetailVO;
import io.ontoaxis.dataset.vo.DatasetFieldVO;
import io.ontoaxis.dataset.vo.DatasetPlanVO;
import io.ontoaxis.dataset.vo.DatasetPreviewVO;
import io.ontoaxis.dataset.vo.DatasetQueryVO;
import io.ontoaxis.dataset.vo.DatasetReleaseVO;
import io.ontoaxis.dataset.vo.DatasetRunVO;
import io.ontoaxis.dataset.vo.DatasetSummaryVO;
import io.ontoaxis.dataset.vo.DatasetVersionVO;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.ListResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据集目录、定义部署及读取。读取操作还需具有来源执行权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/dataset/definition")
@Tag(name = "dataset", description = "数据集")
public class DatasetController {

	private final CurrentIdentityProvider identities;

	private final DatasetCatalogService catalog;

	private final DefaultDatasetService queries;

	public DatasetController(CurrentIdentityProvider identities, DatasetCatalogService catalog,
			DefaultDatasetService queries) {
		this.identities = identities;
		this.catalog = catalog;
		this.queries = queries;
	}

	/** 分页搜索数据集。 */
	@Operation(operationId = "datasetList", summary = "分页搜索数据集")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@GetMapping("/list")
	public PageResponse<DatasetSummaryVO> list(
			@Parameter(description = "名称或说明") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {
		var result = this.catalog.list(this.identities.getCurrentIdentity(), query, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(DatasetSummaryVO::from).toList(), result.total(), page);
	}

	/** 查看当前或指定历史版本。 */
	@Operation(operationId = "datasetDetail", summary = "查看当前或指定历史版本")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@GetMapping("/{id}/detail")
	public DataResponse<DatasetDetailVO> detail(@Parameter(description = "数据集标识") @PathVariable String id,
			@Parameter(description = "定义版本，零为当前版本") @RequestParam(defaultValue = "0") long revision) {
		return describe(id, revision, false);
	}

	/** 只有上游读者可以查看查询逻辑、依赖标识和来源。 */
	@Operation(operationId = "datasetLogic", summary = "查看数据集及来源逻辑")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@PermissionDependencies({ "pipeline:flow:read", "dataconnection:data-source:read" })
	@GetMapping("/{id}/logic")
	public DataResponse<DatasetDetailVO> logic(@Parameter(description = "数据集标识") @PathVariable String id,
			@Parameter(description = "定义版本，零为当前版本") @RequestParam(defaultValue = "0") long revision) {
		return describe(id, revision, true);
	}

	private DataResponse<DatasetDetailVO> describe(String id, long revision, boolean upstream) {
		var result = this.catalog.detail(this.identities.getCurrentIdentity(), id, revision);
		var d = result.definition();
		return DataResponse.success(new DatasetDetailVO(DatasetSummaryVO.from(result.summary()), result.revision(),
				d.name(), d.category(), d.grain(), d.description(), DatasetPlanVO.from(d.plan(), upstream),
				d.fields().stream().map(DatasetFieldVO::from).toList(),
				result.versions().stream().map(v -> DatasetVersionVO.from(v, upstream)).toList()));
	}

	/** 使用保存的规则生成输出。输出数据集与管道版本在一个事务中生效。 */
	@Operation(operationId = "datasetDeploy", summary = "部署管道并更新输出数据集")
	@RequiresPermission(value = "dataset:definition:create", label = "创建输出数据集")
	@PermissionDependencies({ "pipeline:flow:read", "pipeline:flow:publish", "dataconnection:data-source:read",
			"dataset:definition:publish", "dataset:definition:read" })
	@PostMapping("/deploy")
	public ListResponse<DatasetSummaryVO> deploy(@Valid @RequestBody DatasetDeployVO request) {
		return ListResponse
			.success(this.catalog.deploy(this.identities.getCurrentIdentity(), request.flowId(), request.version())
				.stream()
				.map(DatasetSummaryVO::fromOutput)
				.toList());
	}

	/** 按管道查找当前负责人的输出。 */
	@Operation(operationId = "datasetOutputs", summary = "查看管道输出")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@PermissionDependencies("pipeline:flow:read")
	@GetMapping("/outputs")
	public ListResponse<DatasetSummaryVO> outputs(@Parameter(description = "管道标识") @RequestParam String flowId) {
		return ListResponse.success(this.catalog.outputs(this.identities.getCurrentIdentity(), flowId)
			.stream()
			.map(DatasetSummaryVO::fromOutput)
			.toList());
	}

	private DatasetPublishDTO input(DatasetReleaseVO request) {
		return new DatasetPublishDTO(request.name(), request.category(), request.grain(), request.description(),
				request.flowId(), request.release(), request.version(), request.fields() == null ? null
						: request.fields().stream().map(f -> f == null ? null : f.toDTO()).toList());
	}

	/** 仅修改当前输出的元数据。 */
	@Operation(operationId = "datasetUpdate", summary = "编辑数据集元数据")
	@RequiresPermission(value = "dataset:definition:publish", label = "编辑数据集元数据")
	@PermissionDependencies({ "pipeline:flow:read", "dataconnection:data-source:read" })
	@PostMapping("/{id}/update")
	public DataResponse<DatasetSummaryVO> update(@Parameter(description = "数据集标识") @PathVariable String id,
			@RequestBody DatasetReleaseVO request) {
		DatasetSummaryDTO datasetSummary = this.catalog.update(this.identities.getCurrentIdentity(), id,
				input(request));
		DatasetSummaryVO response = DatasetSummaryVO.from(datasetSummary);
		return DataResponse.success(response);
	}

	/** 删除不会影响上游管道或来源。 */
	@Operation(operationId = "datasetDelete", summary = "删除数据集")
	@RequiresPermission(value = "dataset:definition:delete", label = "删除数据集")
	@PostMapping("/{id}/delete")
	public BaseResponse delete(@Parameter(description = "数据集标识") @PathVariable String id,
			@Valid @RequestBody DatasetChangeVO request) {
		this.catalog.delete(this.identities.getCurrentIdentity(), id, request.version());
		return BaseResponse.success();
	}

	/** 实时预览指定版本并统计样例。 */
	@Operation(operationId = "datasetPreview", summary = "实时预览指定版本并统计样例")
	@RequiresPermission(value = "dataset:definition:execute", label = "查询数据集")
	@PermissionDependencies({ "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute" })
	@PostMapping("/{id}/preview")
	public DataResponse<DatasetPreviewVO> preview(@Parameter(description = "数据集标识") @PathVariable String id,
			@RequestBody DatasetQueryVO request) {
		DatasetPreviewDTO datasetPreviewResult = this.queries.read(this.identities.getCurrentIdentity(), id,
				request.toDTO());
		DatasetPreviewVO response = DatasetPreviewVO.from(datasetPreviewResult);
		return DataResponse.success(response);
	}

	/** 受控导出指定版本的有界数据。 */
	@Operation(operationId = "datasetExport", summary = "受控导出指定版本的有界数据")
	@RequiresPermission(value = "dataset:definition:export", label = "导出数据集")
	@PermissionDependencies({ "pipeline:flow:read", "dataconnection:data-source:read",
			"dataconnection:data-source:execute", "dataset:definition:execute" })
	@PostMapping("/{id}/export")
	public DataResponse<DatasetPreviewVO> export(@Parameter(description = "数据集标识") @PathVariable String id,
			@RequestBody DatasetQueryVO request) {
		DatasetPreviewDTO datasetPreview = this.queries.export(this.identities.getCurrentIdentity(), id,
				request.toDTO());
		DatasetPreviewVO response = DatasetPreviewVO.from(datasetPreview);
		return DataResponse.success(response);
	}

	/** 取消本人正在进行的数据集读取。 */
	@Operation(operationId = "datasetCancel", summary = "取消本人正在进行的数据集读取")
	@RequiresPermission(value = "dataset:definition:execute", label = "查询数据集")
	@PostMapping("/{id}/cancel/{requestId}")
	public DataResponse<Boolean> cancel(@Parameter(description = "数据集标识") @PathVariable String id,
			@Parameter(description = "读取标识") @PathVariable String requestId) {
		return DataResponse.success(this.queries.cancel(this.identities.getCurrentIdentity(), id, requestId));
	}

	/** 查看整个目录的下游生效映射，包含固定的定义版本。 */
	@Operation(operationId = "datasetMappings", summary = "查看前一百个生效的对象类型映射")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@PermissionDependencies("object:type:read")
	@GetMapping("/{id}/mappings")
	public ListResponse<String> mappings(@Parameter(description = "数据集标识") @PathVariable String id) {
		return ListResponse.success(this.catalog.mappings(this.identities.getCurrentIdentity(), id));
	}

	/** 查询最近五十次数据集读取记录。 */
	@Operation(operationId = "datasetRuns", summary = "查询最近五十次数据集读取记录")
	@RequiresPermission(value = "dataset:definition:read", label = "查看数据集")
	@GetMapping("/{id}/runs")
	public ListResponse<DatasetRunVO> runs(@Parameter(description = "数据集标识") @PathVariable String id) {
		return ListResponse.success(
				this.catalog.runs(this.identities.getCurrentIdentity(), id).stream().map(DatasetRunVO::from).toList());
	}

}
