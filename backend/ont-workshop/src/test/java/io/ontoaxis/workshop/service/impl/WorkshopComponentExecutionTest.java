package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.ComponentOriginDTO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionRecorder;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 校验组件来源及跨模块执行追踪的边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkshopComponentExecutionTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "subject", "name");

	private final AuthorizationService authorizationService = mock(AuthorizationService.class);

	private final WorkshopAppService workshopAppService = mock(WorkshopAppService.class);

	private final ExecutionRecorder recorder = mock(ExecutionRecorder.class);

	private final WorkshopComponentExecution execution = new WorkshopComponentExecution(
			new WorkshopAccess(this.authorizationService), this.workshopAppService,
			new ExecutionTracer(List.of(this.recorder)));

	/** 独立请求没有组件父段，也无需应用运行权。 */
	@Test
	void standaloneCall() {
		assertThat(this.execution.call(this.actor, null, "ACTION", "act", 1, () -> "ok")).isEqualTo("ok");
		verifyNoInteractions(this.recorder, this.workshopAppService, this.authorizationService);
	}

	/** 跨身份源或撤销运行权时不查应用，不调用实际业务。 */
	@Test
	void rejectsUntrustedOrigin() {
		grant(this.actor, Set.of());
		reject(2, "write", "ACTION", "act", 1);
		grant(new AuthenticatedIdentity("other", this.actor.subject(), "name"), Set.of("workshop:app:run"));
		reject(2, "write", "ACTION", "act", 1);
		verifyNoInteractions(this.recorder, this.workshopAppService);
	}

	/** 核验页面、组件、目标和目标版本，绝不将旧页面关联到新发布。 */
	@Test
	void rejectsMismatchedBindings() {
		publish();
		reject(1, "write", "ACTION", "act", 1);
		reject(2, "missing", "ACTION", "act", 1);
		reject(2, "write", "AGENT", "act", 1);
		reject(2, "write", "ACTION", "other", 1);
		reject(2, "chat", "AGENT", "agent", 2);
		reject(2, "chat", "AGENT", "agent", 0);
		verifyNoInteractions(this.recorder);
	}

	/** 动作和助手均在已校验的应用段内运行，返回后不残留。 */
	@Test
	void tracesOnlyCurrentComponent() {
		publish();
		var position = new ExecutionParentDTO("trace", "span");
		var start = new ExecutionStartDTO(this.actor, "WORKSHOP", "app", 2, "", "", null);
		when(this.recorder.start(start)).thenReturn(position);
		assertThat(this.execution.call(this.actor, new ComponentOriginDTO("app", 2, "chat"), "AGENT", "agent", 3,
				() -> ExecutionTracer.current(this.actor)))
			.isEqualTo(position);
		assertThat(this.execution.call(this.actor, new ComponentOriginDTO("app", 2, "write"), "ACTION", "act", 1,
				() -> ExecutionTracer.current(this.actor)))
			.isEqualTo(position);
		assertThat(ExecutionTracer.current(this.actor)).isNull();
	}

	private void reject(long release, String widget, String kind, String id, long version) {
		var source = new ComponentOriginDTO("app", release, widget);
		assertThatThrownBy(() -> this.execution.call(this.actor, source, kind, id, version, () -> {
			throw new AssertionError();
		})).isInstanceOf(BusinessException.class);
	}

	private void grant(AuthenticatedIdentity identity, Set<String> permissions) {
		when(this.authorizationService.currentAuthorization())
			.thenReturn(new EffectiveAuthorizationDTO(identity, Set.of(), permissions, Map.of(), Map.of()));
	}

	private void publish() {
		grant(this.actor, Set.of("workshop:app:run"));
		var action = new WorkshopWidgetDTO("write", "操作", "ACTION", "set", List.of(), "", "act", 1, Map.of());
		var agent = new WorkshopWidgetDTO("chat", "助手", "AGENT", "", List.of(), "", "agent", 3, Map.of());
		var section = new WorkshopSectionDTO("section", "分区", 2, List.of(action, agent));
		var definition = new WorkshopDefinitionDTO("看板", "", List.of(),
				List.of(new WorkshopPageDTO("page", "首页", List.of(section))));
		var summary = new WorkshopSummaryDTO("app", "看板", "", 3, 2, false, null);
		when(this.workshopAppService.loadPublishedApp(this.actor, "app"))
			.thenReturn(new WorkshopDetailDTO(summary, definition));
	}

}
