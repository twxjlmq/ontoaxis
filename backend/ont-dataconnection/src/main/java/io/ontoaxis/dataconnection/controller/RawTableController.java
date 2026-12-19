package io.ontoaxis.dataconnection.controller;

import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.service.impl.RawTableService;
import io.ontoaxis.dataconnection.service.impl.RawTableSyncService;
import io.ontoaxis.dataconnection.vo.DeleteRawTableVO;
import io.ontoaxis.dataconnection.vo.RawTablePullVO;
import io.ontoaxis.dataconnection.vo.RawTableVO;
import io.ontoaxis.dataconnection.vo.SourceMetadataVO;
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
 * 在数据源详情中管理已拉取的原始表结构。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "rawTable", description = "原始表管理")
@RequestMapping("/api/dataconnection/data-source/{sourceId}/raw-tables")
public class RawTableController {

	private final CurrentIdentityProvider identities;

	private final RawTableService tables;

	private final RawTableSyncService sync;

	public RawTableController(CurrentIdentityProvider identities, RawTableService tables, RawTableSyncService sync) {
		this.identities = identities;
		this.tables = tables;
		this.sync = sync;
	}

	/** 按库名或表名搜索本地登记。 */
	@GetMapping("/list")
	@Operation(operationId = "rawTableList", summary = "分页查询已拉取的原始表")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<RawTableVO> list(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "库或表名") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {
		PageRequest.validateSearch(query, page.getPage(), page.getPageSize());
		var result = this.tables.list(this.identities.getCurrentIdentity(), sourceId, query, page.getPage(),
				page.getPageSize());
		return PageResponse.success(result.items().stream().map(RawTableVO::fromDTO).toList(), result.total(), page);
	}

	/** 在探索树中标注已添加的表。 */
	@GetMapping("/names")
	@Operation(operationId = "registeredTableNames", summary = "查询指定模式已登记的表名")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public ListResponse<String> names(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "库或模式") @RequestParam String schema) {
		return ListResponse.success(tables.names(identities.getCurrentIdentity(), sourceId, schema));
	}

	/** 仅返回上次同步的字段结构。 */
	@GetMapping("/{id}/fields")
	@Operation(operationId = "rawTableFields", summary = "查看原始表字段")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public ListResponse<SourceMetadataVO> fields(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "原始表标识") @PathVariable String id) {
		return ListResponse.success(this.tables.fields(this.identities.getCurrentIdentity(), sourceId, id)
			.stream()
			.map(row -> new SourceMetadataVO(row.name(), row.type()))
			.toList());
	}

	/** 按获准的库表路径拉取，覆盖时要求预期版本。 */
	@PostMapping("/pull")
	@Operation(operationId = "rawTablePull", summary = "拉取或重新同步原始表结构")
	@RequiresPermission(value = "dataconnection:data-source:update", label = "修改或启停数据源")
	public DataResponse<RawTableVO> pull(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Valid @RequestBody RawTablePullVO body) {
		RawTableDTO rawTable = this.sync.pull(this.identities.getCurrentIdentity(), sourceId, body.toDTO());
		RawTableVO response = RawTableVO.fromDTO(rawTable);
		return DataResponse.success(response);
	}

	/** 删除本地原始表登记，源库不受影响。 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "rawTableDelete", summary = "删除原始表登记")
	@RequiresPermission(value = "dataconnection:data-source:delete", label = "删除接口或原始表登记")
	public BaseResponse delete(@Parameter(description = "数据源标识") @PathVariable String sourceId,
			@Parameter(description = "原始表标识") @PathVariable String id, @Valid @RequestBody DeleteRawTableVO body) {
		this.tables.delete(this.identities.getCurrentIdentity(), sourceId, id, body.version());
		return BaseResponse.success();
	}

}
