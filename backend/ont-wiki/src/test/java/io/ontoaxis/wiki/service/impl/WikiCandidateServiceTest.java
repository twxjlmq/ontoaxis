package io.ontoaxis.wiki.service.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiCandidateDTO;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import io.ontoaxis.wiki.repository.impl.JooqWikiRepository;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 同源查重、模型外发和手工整理的业务约束。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WikiCandidateServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqWikiRepository repository = mock(JooqWikiRepository.class);

	private final WikiService wiki = mock(WikiService.class);

	private final TextModelGateway gateway = mock(TextModelGateway.class);

	private final WikiCandidateService service = new WikiCandidateService(repository, wiki, gateway);

	/**
	 * @param model 是否使用模型
	 * @param confirmed 是否同意外发
	 * @return 仅含粘贴材料的输入
	 */
	private WikiCandidateDTO request(boolean model, boolean confirmed) {
		return new WikiCandidateDTO("TEXT", "", 0, "内部资料", "口径", "销售", "TERM", "补充", model ? "provider" : "",
				model ? 2 : 0, model ? "model" : "", confirmed);
	}

	/** 资料指纹查重，不向模型发送已存在的内容。 */
	@Test
	void duplicateDoesNotGenerateAgain() {
		when(repository.duplicate(eq(actor), any())).thenReturn(Optional.of("prior"));
		assertThat(service.candidate(actor, request(true, true)).duplicate()).isTrue();
		verify(wiki).detail(actor, "prior", 0);
		verifyNoInteractions(gateway);
	}

	/** 未确认时不调用模型，拒绝混入业务记录标识或伪造摘录。 */
	@Test
	void rejectsUnconfirmedOrMixedSources() {
		assertThatThrownBy(() -> service.candidate(actor, request(true, false))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.source(actor, "CHAT", "id", "自行提供")).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.source(actor, "TEXT", "id", "材料")).isInstanceOf(BusinessException.class);
		verifyNoInteractions(gateway, wiki);
	}

	/** 模型只能生成正文，来源、版本和类别由本次请求绑定。 */
	@Test
	void modelOnlyControlsBody() {
		when(gateway.open(eq("provider"), eq(2L), eq("model"), any())).thenReturn(context -> {
			assertThat(context.keySet()).containsExactlyInAnyOrder("资料", "补充", "标题", "主题", "类别");
			return "草稿";
		});
		service.candidate(actor, request(true, true));
		var content = ArgumentCaptor.forClass(WikiDefinitionDTO.class);
		var origin = ArgumentCaptor.forClass(WikiOriginDTO.class);
		verify(wiki).store(eq(actor), content.capture(), origin.capture(), eq(new WikiSourceDTO("内部资料", 0, List.of())));
		assertThat(content.getValue().body()).isEqualTo("草稿");
		assertThat(origin.getValue().sourceId()).hasSize(64);
		assertThat(origin.getValue().promptVersion()).isEqualTo(1);
		assertThat(origin.getValue().providerVersion()).isEqualTo(2);
	}

	/** 无模型时保留用户选择的整理材料与补充。 */
	@Test
	void manualDraftDoesNotUseModel() {
		service.candidate(actor, request(false, false));
		var content = ArgumentCaptor.forClass(WikiDefinitionDTO.class);
		verify(wiki).store(eq(actor), content.capture(), any(), any());
		assertThat(content.getValue().body()).contains("内部资料", "补充");
		verifyNoInteractions(gateway);
	}

}
