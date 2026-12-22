package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqActionMutationRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 动作条件不可用于推断受保护属性，试算仍可读取经过投影的结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ActionObjectSecurityTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqObjectTypeRepository types = mock(JooqObjectTypeRepository.class);

	private final ObjectExplorerService objects = mock(ObjectExplorerService.class);

	private final ObjectSecurityService security = mock(ObjectSecurityService.class);

	private final JooqActionMutationRepository mutations = mock(JooqActionMutationRepository.class);

	private final ActionMutationService service = new ActionMutationService(types, mock(JooqLinkTypeRepository.class),
			objects, security, mutations, mock(LinkMappingService.class));

	/** 预览与正式执行均先拒绝写入，不读取提交条件或目标实例。 */
	@Test
	void rejectsBeforeEvaluatingConditions() {
		var action = new ActionDefinitionDTO("Edit", "修改", "", "ACTIVE", "type", "EDIT", "", List.of("client"),
				List.of(), Map.of(), "client", "guess", "");
		var request = new ActionRequestDTO("request", 1, "row", 2, "", 0, "", 0, Map.of("client", "changed"));
		when(types.loadTypeSummary(actor, "type")).thenReturn(new ObjectTypeSummaryDTO("type", "Client", "客户", "",
				"owner", 1, 1, "EXPERIMENTAL", "NORMAL", "", "", null, false));
		var plan = mock(io.ontoaxis.object.dto.ObjectSecurityPlanDTO.class);
		when(plan.protectedType()).thenReturn(true);
		when(security.plan(actor, "type")).thenReturn(plan);
		for (boolean preview : List.of(true, false))
			assertThatThrownBy(() -> service.apply(actor, action, request, preview)).isInstanceOfSatisfying(
					BusinessException.class, failure -> assertThat(failure.code()).isEqualTo("OBJECT_WRITE_DENIED"));
		verifyNoInteractions(objects);
		verify(mutations).lockTypes(actor, "type", "type");
	}

	/** 模拟读取和正式执行校验共用同一可见实例并检查版本，零值只表示读取当前版本。 */
	@Test
	void preservesMaskedInstanceAndChecksVersion() {
		var projected = new ObjectInstanceDTO("row", "", "", Map.of("client", "******"), 2, "", 1, false, null);
		when(objects.instance(actor, "type", "row")).thenReturn(projected);
		assertThat(service.read(actor, "type", "row", 0, false)).isSameAs(projected);
		assertThat(service.read(actor, "type", "row", 2, true)).isSameAs(projected);
		assertThatThrownBy(() -> service.read(actor, "type", "row", 1, false)).isInstanceOfSatisfying(
				BusinessException.class, failure -> assertThat(failure.code()).isEqualTo("ACTION_VERSION_CONFLICT"));
		verify(mutations).lockTypes(actor, "type", "type");
	}

}
