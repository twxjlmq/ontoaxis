package io.ontoaxis.wiki.controller;

import java.util.List;

import jakarta.validation.Valid;

import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.PermissionDependencies;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.DataResponse;
import io.ontoaxis.wiki.service.impl.WikiRetrievalService;
import io.ontoaxis.wiki.vo.WikiCompareVO;
import io.ontoaxis.wiki.vo.WikiHitVO;
import io.ontoaxis.wiki.vo.WikiIndexVO;
import io.ontoaxis.wiki.vo.WikiRetrievalVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生效知识的混合检索、向量索引和差异对照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/wiki/retrieval")
@Tag(name = "WikiRetrieval", description = "知识检索与对照")
public class WikiRetrievalController {

	private final CurrentIdentityProvider currentIdentityProvider;

	private final WikiRetrievalService wikiRetrievalService;

	/**
	 * @param currentIdentityProvider 当前请求身份
	 * @param wikiRetrievalService 正式知识检索
	 */
	public WikiRetrievalController(CurrentIdentityProvider currentIdentityProvider,
			WikiRetrievalService wikiRetrievalService) {
		this.currentIdentityProvider = currentIdentityProvider;
		this.wikiRetrievalService = wikiRetrievalService;
	}

	/**
	 * @param body 关键词和可选的嵌入模型配置
	 * @return 当前可见且生效的词条
	 */
	@PostMapping("/search")
	@Operation(operationId = "wikiRetrievalSearch", summary = "按关键词或混合排名检索知识")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	public DataResponse<List<WikiHitVO>> search(@Valid @RequestBody WikiRetrievalVO body) {
		var matches = this.wikiRetrievalService.search(this.currentIdentityProvider.getCurrentIdentity(), body.query(),
				body.providerId(), body.version(), body.model(), body.confirmed(),
				body.topK() == null ? 10 : body.topK());
		return DataResponse.success(matches.stream()
			.map(hit -> new WikiHitVO(hit.id(), hit.release(), hit.title(), hit.excerpt(), hit.keywordRank(),
					hit.vectorRank(), hit.chunk(), hit.page(), hit.start(), hit.end()))
			.toList());
	}

	/**
	 * @param id 词条标识
	 * @param body 生效版本和经确认的嵌入模型配置
	 * @return 是否完成索引
	 */
	@PostMapping("/{id}/index")
	@Operation(operationId = "wikiRetrievalIndex", summary = "为本人当前发布版本建立向量索引")
	@RequiresPermission(value = "wiki:article:update", label = "编辑知识")
	@PermissionDependencies({ "wiki:article:read", "system:llm-provider:execute" })
	public DataResponse<Boolean> index(@Parameter(description = "词条标识") @PathVariable String id,
			@Valid @RequestBody WikiIndexVO body) {
		this.wikiRetrievalService.index(this.currentIdentityProvider.getCurrentIdentity(), id, body.release(),
				body.providerId(), body.version(), body.model(), body.confirmed(),
				Boolean.TRUE.equals(body.fullText()));
		return DataResponse.success(true);
	}

	/**
	 * @param body 两篇生效知识和经确认的对话模型配置
	 * @return 仅供审阅的差异与可能冲突
	 */
	@PostMapping("/compare")
	@Operation(operationId = "wikiRetrievalCompare", summary = "对照两篇生效知识")
	@RequiresPermission(value = "wiki:article:read", label = "查看知识")
	@PermissionDependencies("system:llm-provider:execute")
	public DataResponse<String> compare(@Valid @RequestBody WikiCompareVO body) {
		String comparison = this.wikiRetrievalService.compare(this.currentIdentityProvider.getCurrentIdentity(),
				body.id(), body.release(), body.otherId(), body.otherRelease(), body.providerId(), body.version(),
				body.model(), body.confirmed());
		return DataResponse.success(comparison);
	}

}
