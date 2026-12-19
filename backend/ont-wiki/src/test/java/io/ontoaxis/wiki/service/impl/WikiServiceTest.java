package io.ontoaxis.wiki.service.impl;

import java.time.Instant;
import java.util.List;
import io.ontoaxis.wiki.dto.WikiEvidenceDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.enums.WikiCommand;
import io.ontoaxis.wiki.repository.impl.JooqWikiRepository;
import io.ontoaxis.wiki.security.WikiAccess;
import io.ontoaxis.wiki.service.WikiReferenceResolver;
import io.ontoaxis.wiki.service.WikiSourceReader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 词条生命周期、来源约束及知识检索授权边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WikiServiceTest {

	private static final String TYPE = "b14bd4e1-bc9b-43f2-bee2-bd301397c1e3";

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqWikiRepository repository = mock(JooqWikiRepository.class);

	private final AuthorizationService permissions = mock(AuthorizationService.class);

	private final WikiReferenceResolver resolver = mock(WikiReferenceResolver.class);

	private final WikiSourceReader reader = mock(WikiSourceReader.class);

	private final DefaultWikiService wiki = new DefaultWikiService(repository, new WikiAccess(permissions), resolver,
			reader);

	/** 来源删除后不能继续从历史版本、工作副本或引用中读取。 */
	@Test
	void invalidatesDeletedOriginAndNestedEvidence() {
		var item = item("PUBLISHED", List.of(), "来源");
		var origin = new WikiOriginDTO("CHAT", "message", 1, "batch", "", "", 0, 0, Instant.now());
		var derived = new WikiDetailDTO(item.summary(), item.definition(), origin);
		when(repository.detail(actor, "article", 0, false)).thenReturn(derived);
		when(repository.detail(actor, "article", 1, false)).thenReturn(derived);
		when(repository.detail(actor, "article", 1, true)).thenReturn(derived);
		when(reader.read(actor, "CHAT", "message")).thenThrow(new BusinessException(404, "MISSING", "已删除"));
		when(permissions.currentAuthorization()).thenReturn(grant(actor, Set.of("wiki:article:read")));
		assertThatThrownBy(() -> wiki.detail(actor, "article", 0)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.detail(actor, "article", 1)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.citation(actor, "article", 1)).isInstanceOf(BusinessException.class);
		when(reader.read(actor, "CHAT", "next"))
			.thenReturn(new WikiSourceDTO("材料", 1, List.of(new WikiEvidenceDTO("article", 1))));
		assertThatThrownBy(() -> wiki.source(actor, "CHAT", "next")).isInstanceOf(BusinessException.class)
			.hasMessageContaining("原始依据");
	}

	/** 复核未达审核条件的定义以及并发修改。 */
	@Test
	void requiresSourceReviewAndCurrentVersion() {
		var item = item("DRAFT", List.of(), "");
		when(repository.detail(actor, "article", 0, false)).thenReturn(item);
		assertThatThrownBy(() -> wiki.transition(actor, "article", 1, WikiCommand.SUBMIT, ""))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(409));
		assertThatThrownBy(() -> wiki.transition(actor, "article", 2, WikiCommand.SUBMIT, ""))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("来源");
		assertThatThrownBy(() -> wiki.transition(actor, "article", 2, WikiCommand.PUBLISH, ""))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("提交审核");
	}

	/** 待审核修订不得绕过流程被编辑、删除或废止。 */
	@Test
	void protectsPendingRevision() {
		var item = item("PENDING", List.of(), "订单规则");
		when(repository.detail(actor, "article", 0, false)).thenReturn(item);
		assertThatThrownBy(() -> wiki.transition(actor, "article", 2, WikiCommand.RETIRE, ""))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.transition(actor, "article", 2, WikiCommand.REJECT, " "))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.delete(actor, "article", 2)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.save(actor, "article", 2, item.definition()))
			.isInstanceOf(BusinessException.class);
	}

	/** 禁止携带其他身份或无权通过问答接口访问知识。 */
	@Test
	void checksSearchIdentityAndReadPermission() {
		var other = new AuthenticatedIdentity("other", "owner", "另一个身份源");
		when(permissions.currentAuthorization()).thenReturn(grant(other, Set.of("wiki:article:read")),
				grant(actor, Set.of()));
		assertThatThrownBy(() -> wiki.search(actor, "订单", 5)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.citation(actor, "article", 1)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(repository);
	}

	/** 引用版本不变，调用人失去依赖访问权后不能继续查看正文。 */
	@Test
	void rejectsRevokedDependencyOnReplay() {
		var ref = new WikiReferenceDTO("PROPERTY", TYPE, "amount");
		var article = item("PUBLISHED", List.of(ref), "规则");
		when(permissions.currentAuthorization()).thenReturn(grant(actor, Set.of("wiki:article:read")));
		when(repository.detail(actor, "article", 1, true)).thenReturn(article);
		when(repository.detail(actor, "article", 1, false)).thenReturn(article);
		when(resolver.canRead(actor, ref)).thenReturn(true, false);
		assertThat(wiki.citation(actor, "article", 1)).isEqualTo(article);
		assertThatThrownBy(() -> wiki.citation(actor, "article", 1)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> wiki.detail(actor, "article", 1)).isInstanceOf(BusinessException.class);
	}

	/** 日期、资源标识和属性引用在入库前通过严格校验。 */
	@Test
	void validatesReferencesAndDates() {
		assertThatThrownBy(() -> WikiValidation.reference(new WikiReferenceDTO("OBJECT", TYPE, "name")))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> WikiValidation.reference(new WikiReferenceDTO("PROPERTY", TYPE, "")))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> WikiValidation.reference(new WikiReferenceDTO("LINK", "1-2-3-4-5", "")))
			.isInstanceOf(BusinessException.class);
		for (String date : List.of("0000-01-01", "2025-02-29", "2025-02-28")) {
			var definition = new WikiDefinitionDTO("订单", "销售", "TERM", "说明", List.of(), "", "依据", date, "2024-01-01",
					List.of());
			assertThatThrownBy(() -> WikiValidation.definition(definition)).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * @param owner 测试身份
	 * @param codes 可用权限
	 * @return 有效授权
	 */
	private EffectiveAuthorizationDTO grant(AuthenticatedIdentity owner, Set<String> codes) {
		return new EffectiveAuthorizationDTO(owner, Set.of(), codes, Map.of(), Map.of());
	}

	/**
	 * @param status 测试状态
	 * @param refs 业务引用
	 * @param source 来源
	 * @return 词条样例
	 */
	private WikiDetailDTO item(String status, List<WikiReferenceDTO> refs, String source) {
		return new WikiDetailDTO(new WikiSummaryDTO("article", "订单", "销售", "TERM", status, 2, 1, "", null),
				new WikiDefinitionDTO("订单", "销售", "TERM", "示例", List.of(), "", source, "", "", refs));
	}

}
