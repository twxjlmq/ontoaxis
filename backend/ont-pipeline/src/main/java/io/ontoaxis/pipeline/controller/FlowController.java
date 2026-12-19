package io.ontoaxis.pipeline.controller;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowIssueDTO;
import io.ontoaxis.pipeline.dto.FlowPreviewDTO;
import io.ontoaxis.pipeline.vo.FlowFieldVO;
import io.ontoaxis.pipeline.vo.FlowOutputVO;
import io.ontoaxis.pipeline.dto.FlowSummaryDTO;
import io.ontoaxis.pipeline.service.impl.DefaultPipelineService;
import io.ontoaxis.pipeline.service.impl.FlowCatalogService;
import io.ontoaxis.pipeline.vo.FlowDetailVO;
import io.ontoaxis.pipeline.vo.FlowIssueVO;
import io.ontoaxis.pipeline.vo.FlowNodeVO;
import io.ontoaxis.pipeline.vo.FlowPreviewRequestVO;
import io.ontoaxis.pipeline.vo.FlowPreviewVO;
import io.ontoaxis.pipeline.vo.FlowSummaryVO;
import io.ontoaxis.pipeline.vo.FlowVersionVO;
import io.ontoaxis.pipeline.vo.SaveFlowVO;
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
 * 管道的规则画布、预览与版本入口。预览另需原始表的预览权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/pipeline/flow")
@Tag(name = "pipelineFlow", description = "数据管道清洗")
public class FlowController {

	private static final String READ = "dataconnection:data-source:read";

	private static final String EXECUTE = "dataconnection:data-source:execute";

	private final CurrentIdentityProvider currentIdentityProvider;

	private final FlowCatalogService flowCatalogService;

	private final DefaultPipelineService pipelineService;

	/** 以当前认证身份绑定管道负责人。 */
	public FlowController(CurrentIdentityProvider currentIdentityProvider, FlowCatalogService flowCatalogService,
			DefaultPipelineService pipelineService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.flowCatalogService = flowCatalogService;
		this.pipelineService = pipelineService;
	}

	/** 按名称和说明搜索。 */
	@GetMapping("/list")
	@Operation(operationId = "pipelineFlowList", summary = "分页查询本人管道")
	@RequiresPermission(value = "pipeline:flow:read", label = "查看数据管道")
	public PageResponse<FlowSummaryVO> list(
			@Parameter(description = "名称或说明关键字") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<FlowSummaryDTO> result = this.flowCatalogService
			.list(this.currentIdentityProvider.getCurrentIdentity(), query, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(FlowSummaryVO::fromDTO).toList(), result.total(), page);
	}

	/** 不指定部署版本时返回保存的规则图。 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "pipelineFlowDetail", summary = "获取规则图与版本")
	@RequiresPermission(value = "pipeline:flow:read", label = "查看数据管道")
	public DataResponse<FlowDetailVO> detail(@Parameter(description = "管道标识") @PathVariable String id,
			@Parameter(description = "历史部署版本") @RequestParam(required = false) Long release) {
		FlowDetailDTO flowDetail = this.flowCatalogService.detail(this.currentIdentityProvider.getCurrentIdentity(), id,
				release);
		FlowDetailVO response = FlowDetailVO.fromDTO(flowDetail);
		return DataResponse.success(response);
	}

	/** 创建本人可编辑的规则图。 */
	@PostMapping("/create")
	@Operation(operationId = "pipelineFlowCreate", summary = "创建管道")
	@RequiresPermission(value = "pipeline:flow:create", label = "创建数据管道")
	public DataResponse<FlowDetailVO> create(@Valid @RequestBody SaveFlowVO body) {
		FlowDetailDTO flowDetail = this.flowCatalogService.save(this.currentIdentityProvider.getCurrentIdentity(), null,
				body.toDTO());
		FlowDetailVO response = FlowDetailVO.fromDTO(flowDetail);
		return DataResponse.success(response);
	}

	/** 保存编辑，不修改历史部署版本。 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "pipelineFlowUpdate", summary = "更新管道")
	@RequiresPermission(value = "pipeline:flow:update", label = "修改数据管道")
	public DataResponse<FlowDetailVO> update(@Parameter(description = "管道标识") @PathVariable String id,
			@Valid @RequestBody SaveFlowVO body) {
		FlowDetailDTO flowDetail = this.flowCatalogService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.toDTO());
		FlowDetailVO response = FlowDetailVO.fromDTO(flowDetail);
		return DataResponse.success(response);
	}

	/** 校验字段并编译参数化 SQL，不取数。 */
	@PostMapping("/compile")
	@Operation(operationId = "pipelineFlowCompile", summary = "检查节点输入与输出")
	@RequiresPermission(value = "pipeline:flow:read", label = "查看数据管道")
	@PermissionDependencies(READ)
	public DataResponse<FlowPreviewVO> compile(@Valid @RequestBody FlowPreviewRequestVO body) {
		return preview(body, false);
	}

	/** 按规则图节点预览。 */
	@PostMapping("/preview")
	@Operation(operationId = "pipelineFlowPreview", summary = "预览规则图中的指定节点")
	@RequiresPermission(value = "pipeline:flow:execute", label = "预览数据管道")
	@PermissionDependencies({ READ, EXECUTE })
	public DataResponse<FlowPreviewVO> preview(@Valid @RequestBody FlowPreviewRequestVO body) {
		return preview(body, true);
	}

	private DataResponse<FlowPreviewVO> preview(FlowPreviewRequestVO body, boolean execute) {
		FlowPreviewDTO flowPreview = this.pipelineService.preview(this.currentIdentityProvider.getCurrentIdentity(),
				body.nodes().stream().map(FlowNodeVO::toDTO).toList(), body.nodeId(), execute);
		FlowPreviewVO response = FlowPreviewVO.fromDTO(flowPreview);
		return DataResponse.success(response);
	}

	/**
	 * @param id 数据管道
	 * @param release 已部署的规则版本
	 * @param outputId 输出节点标识
	 * @return 由固定规则重新读取的当前样例
	 */
	@PostMapping("/{id}/preview")
	@Operation(operationId = "pipelineFlowPreviewRelease", summary = "预览已部署版本")
	@RequiresPermission(value = "pipeline:flow:execute", label = "预览数据管道")
	@PermissionDependencies({ READ, EXECUTE })
	public DataResponse<FlowPreviewVO> previewRelease(@Parameter(description = "管道标识") @PathVariable String id,
			@Parameter(description = "已部署版本") @RequestParam long release,
			@Parameter(description = "输出节点标识") @RequestParam String outputId) {
		FlowPreviewDTO flowPreview = this.pipelineService
			.previewPublished(this.currentIdentityProvider.getCurrentIdentity(), id, release, outputId);
		FlowPreviewVO response = FlowPreviewVO.fromDTO(flowPreview);
		return DataResponse.success(response);
	}

	/**
	 * 确认部署时重新校验版本及输入。
	 * @param id 数据管道
	 * @param body 已保存的图版本
	 * @return 各输出节点的标识、名称和字段
	 */
	@PostMapping("/{id}/validate-deployment")
	@Operation(operationId = "pipelineValidateDeployment", summary = "校验部署并查看数据集输出结构")
	@RequiresPermission(value = "pipeline:flow:publish", label = "部署管道")
	@PermissionDependencies({ READ, "pipeline:flow:read" })
	public ListResponse<FlowOutputVO> validateDeployment(@Parameter(description = "管道标识") @PathVariable String id,
			@Valid @RequestBody FlowVersionVO body) {
		var deployment = this.pipelineService.prepare(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version());
		var outputs = deployment.outputs()
			.stream()
			.map(item -> new FlowOutputVO(item.plan().outputId(), item.name(),
					item.plan().fields().stream().map(FlowFieldVO::fromDTO).toList()))
			.toList();
		return ListResponse.success(outputs);
	}

	/** 删除管道，保留已部署版本。 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "pipelineFlowDelete", summary = "删除管道")
	@RequiresPermission(value = "pipeline:flow:delete", label = "删除数据管道")
	public BaseResponse delete(@Parameter(description = "管道标识") @PathVariable String id,
			@Valid @RequestBody FlowVersionVO body) {
		this.flowCatalogService.remove(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

	/** 列出运行中发现的问题。 */
	@GetMapping("/{id}/issues")
	@Operation(operationId = "pipelineFlowIssues", summary = "查询历史质量问题")
	@RequiresPermission(value = "pipeline:flow:read", label = "查看数据管道")
	public PageResponse<FlowIssueVO> issues(@Parameter(description = "管道标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<FlowIssueDTO> result = this.flowCatalogService
			.issues(this.currentIdentityProvider.getCurrentIdentity(), id, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(FlowIssueVO::fromDTO).toList(), result.total(), page);
	}

}
