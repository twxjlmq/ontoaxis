package io.ontoaxis.aip.controller;

import jakarta.validation.Valid;

import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.ontoaxis.aip.service.impl.AiLogicService;
import io.ontoaxis.aip.vo.AiLogicCreateVO;
import io.ontoaxis.aip.vo.AiLogicUpdateVO;
import io.ontoaxis.aip.vo.AiLogicDetailVO;
import io.ontoaxis.aip.vo.AiLogicSummaryVO;
import io.ontoaxis.aip.vo.AiLogicVersionVO;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 本人的 AI 函数目录、工作配置和发布历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/aip/logic")
@Tag(name = "AiLogic", description = "AIP Logic")
public class AiLogicController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final AiLogicService aiLogicService;

	/**
	 * @param currentIdentityProvider 当前可信身份
	 * @param aiLogicService AI 函数管理
	 */
	public AiLogicController(CurrentIdentityProvider currentIdentityProvider, AiLogicService aiLogicService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.aiLogicService = aiLogicService;
	}

	/**
	 * @param keyword 搜索关键字
	 * @param publishedOnly 是否限定已发布修订
	 * @param page 分页参数
	 * @return 搜索本人 AI 函数结果
	 */
	@GetMapping("/list")
	@Operation(operationId = "aipLogicList", summary = "搜索本人 AI 函数")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public PageResponse<AiLogicSummaryVO> list(
			@Parameter(description = "搜索关键字") @RequestParam(defaultValue = "") String keyword,
			@Parameter(description = "仅查询发布版") @RequestParam(defaultValue = "false") boolean publishedOnly,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		var result = this.aiLogicService.list(actor, keyword, page.getPage(), page.getPageSize(), publishedOnly);
		return PageResponse.success(result.items().stream().map(AiLogicSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id AI 函数标识
	 * @param publishedOnly 是否限定已发布修订
	 * @param page 分页参数
	 * @return 查看保存历史结果
	 */
	@GetMapping("/{id}/versions")
	@Operation(operationId = "aipLogicVersions", summary = "查看保存历史")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public PageResponse<AiLogicSummaryVO> versions(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Parameter(description = "仅查询发布版") @RequestParam(defaultValue = "false") boolean publishedOnly,
			@Valid @ModelAttribute PageRequest page) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		var result = this.aiLogicService.versions(actor, id, page.getPage(), page.getPageSize(), publishedOnly);
		return PageResponse.success(result.items().stream().map(AiLogicSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param id AI 函数标识
	 * @param version 修订版本
	 * @return 查看 AI 函数配置结果
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "aipLogicDetail", summary = "查看 AI 函数配置")
	@RequiresPermission(value = "aip:logic:read", label = "查看 AI 函数")
	public DataResponse<AiLogicDetailVO> detail(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Parameter(description = "修订版本，未指定传零") @RequestParam(defaultValue = "0") long version) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AiLogicDetailDTO aiLogicDetail = this.aiLogicService.detail(actor, id, version);
		AiLogicDetailVO response = AiLogicDetailVO.from(aiLogicDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param body 保存内容
	 * @return 新建 AI 函数结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "aipLogicCreate", summary = "新建 AI 函数")
	@RequiresPermission(value = "aip:logic:create", label = "新建 AI 函数")
	@PermissionDependencies({ "aip:logic:read" })
	public DataResponse<AiLogicDetailVO> create(@Valid @RequestBody AiLogicCreateVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AiLogicDetailDTO aiLogicDetail = this.aiLogicService.save(actor, null, 0, body.definition().toDTO(),
				body.note());
		AiLogicDetailVO response = AiLogicDetailVO.from(aiLogicDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param body 保存内容
	 * @return 编辑 AI 函数结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "aipLogicUpdate", summary = "编辑 AI 函数")
	@RequiresPermission(value = "aip:logic:update", label = "编辑 AI 函数")
	@PermissionDependencies({ "aip:logic:read" })
	public DataResponse<AiLogicDetailVO> update(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicUpdateVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AiLogicDetailDTO aiLogicDetail = this.aiLogicService.save(actor, id, body.version(), body.definition().toDTO(),
				body.note());
		AiLogicDetailVO response = AiLogicDetailVO.from(aiLogicDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param body 预期工作版本
	 * @return 发布 AI 函数结果
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "aipLogicPublish", summary = "发布 AI 函数")
	@RequiresPermission(value = "aip:logic:publish", label = "发布 AI 函数")
	@PermissionDependencies({ "aip:logic:read" })
	public DataResponse<AiLogicDetailVO> publish(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicVersionVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		AiLogicDetailDTO aiLogicDetail = this.aiLogicService.publish(actor, id, body.version());
		AiLogicDetailVO response = AiLogicDetailVO.from(aiLogicDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id AI 函数标识
	 * @param body 预期工作版本
	 * @return 删除 AI 函数结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "aipLogicDelete", summary = "删除 AI 函数")
	@RequiresPermission(value = "aip:logic:delete", label = "删除 AI 函数")
	@PermissionDependencies({ "aip:logic:read" })
	public BaseResponse delete(@Parameter(description = "AI 函数标识") @PathVariable String id,
			@Valid @RequestBody AiLogicVersionVO body) {
		var actor = this.currentIdentityProvider.getCurrentIdentity();
		this.aiLogicService.delete(actor, id, body.version());
		return BaseResponse.success();
	}

}
