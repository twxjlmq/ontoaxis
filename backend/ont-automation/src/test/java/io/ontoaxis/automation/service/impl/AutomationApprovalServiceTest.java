package io.ontoaxis.automation.service.impl;

import java.util.Collections;
import java.util.List;

import io.ontoaxis.automation.repository.impl.JooqAutomationApprovalRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 校验固定审批链、重试读取与审批意见边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationApprovalServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final ActionReviewerService reviewers = mock(ActionReviewerService.class);

	private final JooqAutomationApprovalRepository repository = mock(JooqAutomationApprovalRepository.class);

	private final AutomationApprovalService service = new AutomationApprovalService(reviewers, repository);

	@Test
	void rejectsEmptyOversizeAndSelfReviewBeforeAccessingPermissions() {
		for (var invalid : List.of(List.<String>of(), Collections.nCopies(11, "person"), List.of("owner"),
				List.of(" "))) {
			assertThatThrownBy(() -> service.validate(actor, invalid)).isInstanceOf(BusinessException.class);
		}
		verifyNoInteractions(reviewers, repository);
	}

	@Test
	void requiresDistinctEligibleReviewersAtEveryLevel() {
		when(reviewers.eligible(actor, "a")).thenReturn(true);
		when(reviewers.eligible(actor, "b")).thenReturn(true);
		service.validate(actor, List.of("a", "b"));
		assertThatThrownBy(() -> service.validate(actor, List.of("a", "b", "a"))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.validate(actor, List.of("a", "disabled")))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(repository);
	}

	@Test
	void returnsThePersistedDecisionWithoutRevalidatingPastReviewers() {
		var chain = List.of("a", "b");
		when(repository.request(actor, "run", 2, "gate", "复核", chain)).thenReturn("PENDING", "APPROVED", "REJECTED");
		assertThat(service.request(actor, "run", 2, "gate", "复核", chain)).isEqualTo("PENDING");
		assertThat(service.request(actor, "run", 2, "gate", "复核", chain)).isEqualTo("SUCCEEDED");
		assertThat(service.request(actor, "run", 2, "gate", "复核", chain)).isEqualTo("REJECTED");
		verifyNoInteractions(reviewers);
	}

	@Test
	void validatesAndNormalizesTheDecisionBeforeWriting() {
		var reviewer = new AuthenticatedIdentity("issuer", "a", "审批人");
		assertThatThrownBy(() -> service.decide(reviewer, "id", false, "a".repeat(501)))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.decide(reviewer, "id", false, "a\0")).isInstanceOf(BusinessException.class);
		verifyNoInteractions(repository);
		service.decide(reviewer, "id", false, "  需要补充说明  ");
		verify(repository).decide(reviewer, "id", false, "需要补充说明");
	}

}
