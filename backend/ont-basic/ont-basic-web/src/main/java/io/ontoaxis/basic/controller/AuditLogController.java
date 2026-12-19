package io.ontoaxis.basic.controller;

import java.time.OffsetDateTime;

import jakarta.validation.Valid;

import io.ontoaxis.basic.audit.AuditCategory;
import io.ontoaxis.basic.dto.AuditEntryDTO;
import io.ontoaxis.basic.service.AuditQueryService;
import io.ontoaxis.basic.vo.AuditEntryVO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.authorization.DataScopeService;
import io.ontoaxis.core.security.permission.RequiresPermission;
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
 * 操作、登录与安全审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "auditLog", description = "操作、登录与安全审计")
@RestController
@RequestMapping("/api/system/audit")

public class AuditLogController {

	private static final String OPERATION_READ = "system:operation-log:read";

	private static final String LOGIN_READ = "system:login-log:read";

	private static final String SECURITY_READ = "system:security-log:read";

	private final DataScopeService dataScopeService;

	private final AuditQueryService auditQueryService;

	/**
	 * 注入操作、登录与安全审计的依赖。
	 * @param dataScopeService 当前操作的审计主体范围
	 * @param auditQueryService 审计查询服务
	 */
	public AuditLogController(DataScopeService dataScopeService, AuditQueryService auditQueryService) {
		this.dataScopeService = dataScopeService;
		this.auditQueryService = auditQueryService;
	}

	/**
	 * 分页查询操作日志。
	 * @param q 操作者、目标、操作或资源关键词
	 * @param start 起始时间，含
	 * @param end 结束时间，不含
	 * @param pageRequest 分页
	 * @return 日志页
	 */
	@GetMapping("/operation/list")
	@Operation(operationId = "operationLogList", summary = "查看操作日志")
	@RequiresPermission(value = OPERATION_READ, label = "查看操作日志")
	public PageResponse<AuditEntryVO> operation(
			@Parameter(description = "搜索词") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "起始时间，含") @RequestParam(required = false) OffsetDateTime start,
			@Parameter(description = "结束时间，不含") @RequestParam(required = false) OffsetDateTime end,
			@Valid @ModelAttribute PageRequest pageRequest) {
		return queryAuditPage(this.dataScopeService.getCurrentUserDataScope(OPERATION_READ), AuditCategory.OPERATION, q,
				start, end, pageRequest);
	}

	/**
	 * 分页查询登录日志。
	 * @param q 操作者、目标、操作或资源关键词
	 * @param start 起始时间，含
	 * @param end 结束时间，不含
	 * @param pageRequest 分页
	 * @return 日志页
	 */
	@GetMapping("/login/list")
	@Operation(operationId = "loginLogList", summary = "查看登录日志")
	@RequiresPermission(value = LOGIN_READ, label = "查看登录日志")
	public PageResponse<AuditEntryVO> login(@Parameter(description = "搜索词") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "起始时间，含") @RequestParam(required = false) OffsetDateTime start,
			@Parameter(description = "结束时间，不含") @RequestParam(required = false) OffsetDateTime end,
			@Valid @ModelAttribute PageRequest pageRequest) {
		return queryAuditPage(this.dataScopeService.getCurrentUserDataScope(LOGIN_READ), AuditCategory.LOGIN, q, start,
				end, pageRequest);
	}

	/**
	 * 分页查询安全审计。
	 * @param q 操作者、目标、操作或资源关键词
	 * @param start 起始时间，含
	 * @param end 结束时间，不含
	 * @param pageRequest 分页
	 * @return 日志页
	 */
	@GetMapping("/security/list")
	@Operation(operationId = "securityLogList", summary = "查看安全审计")
	@RequiresPermission(value = SECURITY_READ, label = "查看安全审计")
	public PageResponse<AuditEntryVO> security(
			@Parameter(description = "搜索词") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "起始时间，含") @RequestParam(required = false) OffsetDateTime start,
			@Parameter(description = "结束时间，不含") @RequestParam(required = false) OffsetDateTime end,
			@Valid @ModelAttribute PageRequest pageRequest) {
		return queryAuditPage(this.dataScopeService.getCurrentUserDataScope(SECURITY_READ), AuditCategory.SECURITY, q,
				start, end, pageRequest);
	}

	/**
	 * 统一转换分页结果。
	 * @param scope 操作人范围
	 * @param category 授权类别
	 * @param q 查询词
	 * @param start 起始时间
	 * @param end 结束时间
	 * @param request 分页
	 * @return 当前页及匹配条数
	 */
	private PageResponse<AuditEntryVO> queryAuditPage(UserDataScopeDTO scope, AuditCategory category, String q,
			OffsetDateTime start, OffsetDateTime end, PageRequest request) {
		AccessPage<AuditEntryDTO> result = this.auditQueryService.findEntries(scope, category, q, start, end,
				request.getPage(), request.getPageSize());
		return PageResponse.success(result.items().stream().map(AuditEntryVO::fromDTO).toList(), result.total(),
				request);
	}

}
