package io.ontoaxis.wiki.controller;

import jakarta.validation.Valid;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.wiki.service.impl.WikiCandidateService;
import io.ontoaxis.wiki.vo.WikiCandidateResultVO;
import io.ontoaxis.wiki.vo.WikiCandidateVO;
import io.ontoaxis.wiki.vo.WikiDetailVO;
import io.ontoaxis.wiki.vo.WikiExcerptVO;
import io.ontoaxis.wiki.vo.WikiSourceVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 经用户核对后生成可编辑草稿，不触发发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/wiki/article")
@Tag(name = "WikiCandidate", description = "知识沉淀")
public class WikiCandidateController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final WikiCandidateService wikiCandidateService;

	/**
	 * @param currentIdentityProvider 当前请求身份
	 * @param wikiCandidateService 来源预览与整理
	 */
	public WikiCandidateController(CurrentIdentityProvider currentIdentityProvider,
			WikiCandidateService wikiCandidateService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.wikiCandidateService = wikiCandidateService;
	}

	/**
	 * @param body 来源定位
	 * @return 授权后可用于提炼的内容
	 */
	@PostMapping("/source")
	@Operation(operationId = "wikiSource", summary = "预览知识来源")
	@RequiresPermission(value = "wiki:article:create", label = "新建知识")
	@PermissionDependencies("wiki:article:read")
	public DataResponse<WikiExcerptVO> source(@Valid @RequestBody WikiSourceVO body) {
		var source = this.wikiCandidateService.source(this.currentIdentityProvider.getCurrentIdentity(), body.kind(),
				body.sourceId(), body.text());
		return DataResponse.success(new WikiExcerptVO(source.excerpt(), source.version()));
	}

	/**
	 * @param body 来源、版本和本次整理参数
	 * @return 可编辑草稿或重复来源提示
	 */
	@PostMapping("/candidate")
	@Operation(operationId = "wikiCandidate", summary = "沉淀为知识草稿")
	@RequiresPermission(value = "wiki:article:create", label = "新建知识")
	@PermissionDependencies("wiki:article:read")
	public DataResponse<WikiCandidateResultVO> candidate(@Valid @RequestBody WikiCandidateVO body) {
		var result = this.wikiCandidateService.candidate(this.currentIdentityProvider.getCurrentIdentity(),
				body.toDTO());
		return DataResponse.success(new WikiCandidateResultVO(WikiDetailVO.from(result.article()), result.duplicate()));
	}

}
