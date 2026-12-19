package io.ontoaxis.wiki.service.impl;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiEmbeddingDTO;
import io.ontoaxis.wiki.dto.WikiHitDTO;
import io.ontoaxis.wiki.dto.WikiPassageDTO;
import io.ontoaxis.wiki.dto.WikiScoreDTO;
import io.ontoaxis.wiki.dto.WikiSnippetDTO;
import io.ontoaxis.wiki.config.WikiRetrievalProperties;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.security.WikiAccess;
import io.ontoaxis.llm.service.EmbeddingGateway;
import io.ontoaxis.wiki.service.WikiService;
import io.ontoaxis.wiki.util.WikiPassages;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证知识检索的外发边界、融合排序与返回前复核。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WikiRetrievalServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final WikiService wiki = mock(WikiService.class);

	private final EmbeddingGateway embeddings = mock(EmbeddingGateway.class);

	private final TextModelGateway model = mock(TextModelGateway.class);

	private final WikiAccess access = mock(WikiAccess.class);

	private final WikiRetrievalService retrieval = new WikiRetrievalService(wiki, access, embeddings, model,
			new WikiRetrievalProperties(2, 0.2, 16));

	/** 只为最终选中的词条批量返回数据库摘录。 */
	private void snippets(String excerpt) {
		when(wiki.snippets(eq(actor), anyList(), anyString())).thenAnswer(invocation -> {
			List<WikiScoreDTO> selected = invocation.getArgument(1);
			assertThat(selected).hasSizeLessThanOrEqualTo(10);
			return selected.stream()
				.collect(Collectors.toMap(WikiScoreDTO::id, item -> new WikiSnippetDTO("标题",
						new WikiPassageDTO(item.start(), item.end(), item.page(), excerpt))));
		});
	}

	/** 无模型时只按关键词排名，去掉空白后再检索，摘要不截断补充平面字符。 */
	@Test
	void usesOnlyKeywordsWithoutAModel() {
		var candidates = IntStream.range(0, 15)
			.mapToObj(i -> new WikiScoreDTO("id" + i, 2, i == 14 ? 4 : 1, null, 0, 0, 0, 180, false))
			.toList();
		when(wiki.candidates(actor, "发货", null)).thenReturn(candidates);
		snippets("测".repeat(179) + "📦");
		var hits = retrieval.search(actor, " 发货 ", "", 0, "", false, 10);
		assertThat(hits).hasSize(10);
		assertThat(hits.getFirst())
			.isEqualTo(new WikiHitDTO("id14", 2, "标题", "测".repeat(179) + "📦", 1, 0, 0, 0, 0, 180));
		verifyNoInteractions(model, embeddings);
		verify(wiki, never()).citation(any(), anyString(), anyLong());
	}

	/** 原始距离与关键词匹配级别不直接相加，两路次名可以优先于单路首名。 */
	@Test
	void fusesByRankAndKeepsBothRanks() {
		when(embeddings.embed("provider", 4, "embed", "查询")).thenReturn(new float[] { 1, 0 });
		when(wiki.candidates(eq(actor), eq("查询"), any(WikiEmbeddingDTO.class)))
			.thenReturn(List.of(new WikiScoreDTO("a", 1, 4, null, 0, 0, 0, 180, false),
					new WikiScoreDTO("b", 1, 0, 0.05, 0, 0, 0, 180, false),
					new WikiScoreDTO("c", 1, 1, 0.65, 0, 0, 0, 180, false)));
		snippets("正文");
		var hits = retrieval.search(actor, "查询", "provider", 4, "embed", true, 10);
		assertThat(hits.getFirst()).isEqualTo(new WikiHitDTO("c", 1, "标题", "正文", 2, 2, 0, 0, 0, 180));
		// 单路第一名的 RRF 得分相同，二次重排优先显示高相似度的片段。
		assertThat(hits.get(1).id()).isEqualTo("b");
		assertThat(hits.get(1).keywordRank()).isZero();
		assertThat(hits.get(1).vectorRank()).isOne();
		assertThat(hits.getLast().id()).isEqualTo("a");
		assertThat(hits.getLast().keywordRank()).isOne();
		assertThat(hits.getLast().vectorRank()).isZero();
	}

	/** 正交、反向和低相似度的向量不参与融合，仍保留其中的关键词命中。 */
	@Test
	void excludesWeakVectorsBeforeRanking() {
		when(embeddings.embed("p", 1, "m", "词")).thenReturn(new float[] { 1, 0 });
		when(wiki.candidates(eq(actor), eq("词"), any(WikiEmbeddingDTO.class)))
			.thenReturn(List.of(new WikiScoreDTO("orthogonal", 1, 0, 1d, 0, 0, 0, 180, false),
					new WikiScoreDTO("opposite", 1, 0, 2d, 0, 0, 0, 180, false),
					new WikiScoreDTO("weak", 1, 0, 0.95, 0, 0, 0, 180, false),
					new WikiScoreDTO("keyword", 1, 2, 1.2, 0, 0, 0, 180, false)));
		snippets("摘录");
		assertThat(retrieval.search(actor, "词", "p", 1, "m", true, 10))
			.containsExactly(new WikiHitDTO("keyword", 1, "标题", "摘录", 1, 0, 0, 0, 0, 180));
	}

	/** 提供商切换模型导致维度改变，阻止不同向量空间共用索引。 */
	@Test
	void rejectsValidButDifferentDimensions() {
		when(embeddings.embed("p", 1, "m", "词")).thenReturn(new float[] { 1, 0, 1 });
		assertThatThrownBy(() -> retrieval.search(actor, "词", "p", 1, "m", true, 10))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("维度");
		verifyNoInteractions(wiki);
	}

	/** 对照生成结束后模型配置失效，不能返回已产生的结果。 */
	@Test
	void rechecksTheRegisteredModelWithoutASecondInference() {
		when(wiki.citation(actor, "a", 1)).thenReturn(article("a", "甲"));
		when(wiki.citation(actor, "b", 1)).thenReturn(article("b", "乙"));
		when(model.open(eq("p"), eq(1L), eq("m"), anyString())).thenReturn(fields -> "结果")
			.thenThrow(new BusinessException(409, "MODEL_CHANGED", "模型已切换"));
		assertThatThrownBy(() -> retrieval.compare(actor, "a", 1, "b", 1, "p", 1, "m", true))
			.isInstanceOf(BusinessException.class)
			.hasMessage("模型已切换");
	}

	/** 拒绝配置不全和未确认的请求，不能自动降级或探测词条。 */
	@Test
	void confirmsBeforeLoadingOrSendingContent() {
		assertThatThrownBy(() -> retrieval.search(actor, "词", "provider", 1, "", true, 10))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> retrieval.search(actor, "词", "provider", 1, "embed", false, 10))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> retrieval.index(actor, "a", 1, "provider", 1, "embed", false, true))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> retrieval.compare(actor, "a", 1, "b", 1, "provider", 1, "chat", false))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(wiki, embeddings, model);
	}

	/** 空、零、无限、非数值或超长向量均不能覆盖旧索引。 */
	@Test
	void rejectsInvalidVectors() {
		when(wiki.citation(actor, "a", 1)).thenReturn(article("a", "正文"));
		for (float[] invalid : List.of(new float[0], new float[] { 0, 0 }, new float[] { 1, Float.NaN },
				new float[] { Float.POSITIVE_INFINITY }, new float[16001])) {
			when(embeddings.embed("p", 1, "m", "标题\n正文")).thenReturn(invalid);
			assertThatThrownBy(() -> retrieval.index(actor, "a", 1, "p", 1, "m", true, true))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("模型");
		}
		verify(wiki, never()).index(any(), anyString(), anyLong(), any());
	}

	/** 模型推理结束后词条被撤销，禁止交付对照结果。 */
	@Test
	void rechecksBothSourcesBeforeReturning() {
		String text = "📦".repeat(2000);
		var a = article("a", "【PDF 原件 1234】\n" + text + "截断");
		var b = article("b", "乙");
		when(wiki.citation(actor, "a", 1)).thenReturn(a);
		when(wiki.citation(actor, "b", 1)).thenReturn(b).thenThrow(new BusinessException(404, "MISSING", "已废止"));
		when(model.open(eq("p"), eq(1L), eq("m"), anyString())).thenReturn(data -> {
			assertThat(data).isEqualTo(Map.of("first", "标题\n" + text, "second", "标题\n乙"));
			return "差异";
		});
		assertThatThrownBy(() -> retrieval.compare(actor, "a", 1, "b", 1, "p", 1, "m", true))
			.isInstanceOf(BusinessException.class)
			.hasMessage("已废止");
	}

	/**
	 * 按页隔离与 Unicode 码点偏移，排除原件标识，空问题回到开头。
	 */
	@Test
	void locatesEvidenceAcrossPages() {
		String body = "【PDF 原件 1234】\n【PDF 第 1 页】\n" + "📦".repeat(2500) + "\n【PDF 第 2 页】\n提交退款申请";
		var hit = WikiPassages.select(body, "退款申请需要什么材料", 1).getFirst();
		assertThat(hit.page()).isEqualTo(2);
		assertThat(hit.text()).isEqualTo("提交退款申请");
		assertThat(hit.end()).isEqualTo(body.codePointCount(0, body.length()));
		assertThat(WikiPassages.select(body, "", 1).getFirst().text()).isEqualTo("📦".repeat(1500));
		assertThat(WikiPassages.split(body)).allMatch(item -> !item.text().contains("PDF"));
	}

	/**
	 * 全篇外发必须获得明确确认，超出分块预算时不能先发送部分内容。
	 */
	@Test
	void checksScopeAndBudgetBeforeAnyRequest() {
		var longBody = article("a", "文".repeat(2100));
		var pages = article("b", "【PDF 第 1 页】\n文\n".repeat(17));
		when(wiki.citation(actor, "a", 1)).thenReturn(longBody);
		when(wiki.citation(actor, "b", 1)).thenReturn(pages);
		assertThatThrownBy(() -> retrieval.index(actor, "a", 1, "p", 1, "m", true, false))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> retrieval.index(actor, "b", 1, "p", 1, "m", true, true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(embeddings);
	}

	/**
	 * 第二块前来源失效时中止本次重建，旧索引可保留。
	 */
	@Test
	void stopsOnSourceChangeDuringIndexing() {
		when(wiki.citation(actor, "a", 1)).thenReturn(article("a", "文".repeat(2100)))
			.thenThrow(new BusinessException(404, "MISSING", "已废止"));
		when(embeddings.embed("p", 1, "m", "标题\n" + "文".repeat(1500))).thenReturn(new float[] { 1, 0 });
		assertThatThrownBy(() -> retrieval.index(actor, "a", 1, "p", 1, "m", true, true))
			.isInstanceOf(BusinessException.class)
			.hasMessage("已废止");
		verify(embeddings).embed(anyString(), anyLong(), anyString(), anyString());
		verify(wiki, never()).index(any(), anyString(), anyLong(), any());
	}

	/**
	 * @param id 模拟词条标识
	 * @param body 模拟的正文
	 * @return 生效知识
	 */
	private WikiDetailDTO article(String id, String body) {
		return new WikiDetailDTO(new WikiSummaryDTO(id, "标题", "主题", "RULE", "PUBLISHED", 3, 1, "", null),
				new WikiDefinitionDTO("标题", "主题", "RULE", body, List.of(), "", "", "", "", List.of()));
	}

}
