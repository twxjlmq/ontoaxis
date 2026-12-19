package io.ontoaxis.wiki.controller;

import java.util.List;

import jakarta.validation.Valid;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.web.web.PageResponse;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.dto.WikiSearchDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.enums.WikiCommand;
import io.ontoaxis.wiki.service.WikiService;
import io.ontoaxis.wiki.vo.WikiDetailVO;
import io.ontoaxis.wiki.vo.WikiSummaryVO;
import io.ontoaxis.wiki.vo.WikiVersionVO;
import io.ontoaxis.wiki.vo.WikiWriteVO;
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
 * 个人知识目录、草稿及审核发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/wiki/article")
@Tag(name = "WikiArticle", description = "知识管理")
public class WikiArticleController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final WikiService wikiService;

	/**
	 * @param currentIdentityProvider 请求主体
	 * @param wikiService 知识服务
	 */
	public WikiArticleController(CurrentIdentityProvider currentIdentityProvider, WikiService wikiService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.wikiService = wikiService;
	}

	/**
	 * @param q 关键词
	 * @param topic 目录主题
	 * @param category 知识类别
	 * @param status 工作状态
	 * @param kind 引用类别
	 * @param refId 目标标识
	 * @param property 属性编码
	 * @param published 仅返回生效发布
	 * @param page 分页参数
	 * @return 分页查询知识
	 */
	@GetMapping("/list")
	@Operation(operationId = "wikiArticleList", summary = "分页查询知识")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	public PageResponse<WikiSummaryVO> list(@Parameter(description = "关键词") @RequestParam(defaultValue = "") String q,
			@Parameter(description = "目录主题") @RequestParam(defaultValue = "") String topic,
			@Parameter(description = "知识类别") @RequestParam(defaultValue = "") String category,
			@Parameter(description = "工作状态") @RequestParam(defaultValue = "") String status,
			@Parameter(description = "引用类别") @RequestParam(defaultValue = "") String kind,
			@Parameter(description = "目标标识") @RequestParam(defaultValue = "") String refId,
			@Parameter(description = "属性编码") @RequestParam(defaultValue = "") String property,
			@Parameter(description = "仅返回生效发布") @RequestParam(defaultValue = "false") boolean published,
			@Valid @ModelAttribute PageRequest page) {
		WikiReferenceDTO reference = kind.isEmpty() && refId.isEmpty() && property.isEmpty() ? null
				: new WikiReferenceDTO(kind, refId, property);
		WikiSearchDTO search = new WikiSearchDTO(q, topic, category, status, reference, published);
		AccessPage<WikiSummaryDTO> result = this.wikiService.list(this.currentIdentityProvider.getCurrentIdentity(),
				search, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(WikiSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @return 获取目录主题
	 */
	@GetMapping("/topics")
	@Operation(operationId = "wikiArticleTopics", summary = "获取目录主题")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	public DataResponse<List<String>> topics() {
		return DataResponse.success(this.wikiService.topics(this.currentIdentityProvider.getCurrentIdentity()));
	}

	/**
	 * @param id 知识标识
	 * @param release 发布序号，零为工作定义
	 * @return 查看工作定义或历史版本
	 */
	@GetMapping("/{id}/detail")
	@Operation(operationId = "wikiArticleDetail", summary = "查看工作定义或历史版本")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	public DataResponse<WikiDetailVO> detail(@Parameter(description = "知识标识") @PathVariable String id,
			@Parameter(description = "发布序号，零为工作定义") @RequestParam(defaultValue = "0") long release) {
		WikiDetailDTO wikiDetail = this.wikiService.detail(this.currentIdentityProvider.getCurrentIdentity(), id,
				release);
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 知识标识
	 * @param page 分页参数
	 * @return 查看发布历史
	 */
	@GetMapping("/{id}/history")
	@Operation(operationId = "wikiArticleHistory", summary = "查看发布历史")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	public PageResponse<WikiSummaryVO> history(@Parameter(description = "知识标识") @PathVariable String id,
			@Valid @ModelAttribute PageRequest page) {
		AccessPage<WikiSummaryDTO> result = this.wikiService.history(this.currentIdentityProvider.getCurrentIdentity(),
				id, page.getPage(), page.getPageSize());
		return PageResponse.success(result.items().stream().map(WikiSummaryVO::from).toList(), result.total(), page);
	}

	/**
	 * @param body 词条内容与工作版本
	 * @return 新建知识结果
	 */
	@PostMapping("/create")
	@Operation(operationId = "wikiArticleCreate", summary = "新建知识")
	@RequiresPermission(value = "wiki:article:create", label = "新建知识")
	@PermissionDependencies({ "wiki:article:read" })
	public DataResponse<WikiDetailVO> create(@Valid @RequestBody WikiWriteVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.save(this.currentIdentityProvider.getCurrentIdentity(), "",
				body.version(), body.definition().toDTO());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 词条内容与工作版本
	 * @return 修改知识结果
	 */
	@PostMapping("/{id}/update")
	@Operation(operationId = "wikiArticleUpdate", summary = "修改知识")
	@RequiresPermission(value = "wiki:article:update", label = "编辑知识")
	@PermissionDependencies({ "wiki:article:read" })
	public DataResponse<WikiDetailVO> update(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiWriteVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.save(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), body.definition().toDTO());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 工作版本及意见
	 * @return 提交审核结果
	 */
	@PostMapping("/{id}/submit")
	@Operation(operationId = "wikiArticleSubmit", summary = "提交审核")
	@RequiresPermission(value = "wiki:article:update", label = "编辑知识")
	@PermissionDependencies({ "wiki:article:read" })
	public DataResponse<WikiDetailVO> submit(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiVersionVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.transition(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), WikiCommand.SUBMIT, body.comment());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 工作版本及意见
	 * @return 驳回修订结果
	 */
	@PostMapping("/{id}/reject")
	@Operation(operationId = "wikiArticleReject", summary = "驳回修订")
	@RequiresPermission(value = "wiki:article:review", label = "审核知识")
	@PermissionDependencies({ "wiki:article:read" })
	public DataResponse<WikiDetailVO> reject(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiVersionVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.transition(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), WikiCommand.REJECT, body.comment());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 工作版本及意见
	 * @return 审核发布结果
	 */
	@PostMapping("/{id}/publish")
	@Operation(operationId = "wikiArticlePublish", summary = "审核发布")
	@RequiresPermission(value = "wiki:article:publish", label = "发布知识")
	@PermissionDependencies({ "wiki:article:read", "wiki:article:review" })
	public DataResponse<WikiDetailVO> publish(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiVersionVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.transition(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), WikiCommand.PUBLISH, body.comment());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 工作版本及意见
	 * @return 废止知识结果
	 */
	@PostMapping("/{id}/retire")
	@Operation(operationId = "wikiArticleRetire", summary = "废止知识")
	@RequiresPermission(value = "wiki:article:publish", label = "发布知识")
	@PermissionDependencies({ "wiki:article:read" })
	public DataResponse<WikiDetailVO> retire(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiVersionVO body) {
		WikiDetailDTO wikiDetail = this.wikiService.transition(this.currentIdentityProvider.getCurrentIdentity(), id,
				body.version(), WikiCommand.RETIRE, body.comment());
		WikiDetailVO response = WikiDetailVO.from(wikiDetail);
		return DataResponse.success(response);
	}

	/**
	 * @param id 词条标识
	 * @param body 工作版本及意见
	 * @return 删除知识结果
	 */
	@PostMapping("/{id}/delete")
	@Operation(operationId = "wikiArticleDelete", summary = "删除知识")
	@RequiresPermission(value = "wiki:article:delete", label = "删除知识")
	@PermissionDependencies({ "wiki:article:read" })
	public BaseResponse delete(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiVersionVO body) {
		this.wikiService.delete(this.currentIdentityProvider.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

}
