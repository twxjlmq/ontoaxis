package io.ontoaxis.dataconnection.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.dto.RawTableSummaryDTO;
import io.ontoaxis.dataconnection.service.impl.RawTableService;
import io.ontoaxis.dataconnection.vo.RawTableSummaryVO;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨数据库来源浏览原始表登记，结构维护复用 {@link RawTableController}。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@Tag(name = "rawTable", description = "原始表管理")
@RequestMapping("/api/dataconnection/raw-table")
public class RawTableManagementController {

	private final CurrentIdentityProvider identities;

	private final RawTableService tables;

	/**
	 * 使用当前登录身份限制可查询的数据源。
	 * @param identities 当前身份提供方
	 * @param tables 原始表服务
	 */
	public RawTableManagementController(CurrentIdentityProvider identities, RawTableService tables) {
		this.identities = identities;
		this.tables = tables;
	}

	/**
	 * 查询本人负责的数据库下已保存的表结构摘要。
	 * @param sourceId 数据源标识，留空时查询全部可见来源
	 * @param query 数据源名称、库名或表名关键字
	 * @param page 分页条件
	 * @return 含来源和版本的原始表分页结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "rawTableManagementList", summary = "跨数据源分页查询本人已登记的原始表")
	@RequiresPermission(value = "dataconnection:data-source:read", label = "查看数据源")
	public PageResponse<RawTableSummaryVO> list(
			@Parameter(description = "数据源标识，留空时不限来源") @RequestParam(required = false) String sourceId,
			@Parameter(description = "数据源名称、库名或表名") @RequestParam(defaultValue = "") String query,
			@Valid @ModelAttribute PageRequest page) {

		AccessPage<RawTableSummaryDTO> result = this.tables.listOwned(this.identities.getCurrentIdentity(), sourceId,
				query, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(RawTableSummaryVO::fromDTO).toList(), result.total(),
				page);
	}

}
