package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.logic.security.LogicExecutionAccess;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 受限凭据执行函数时必须复用该请求的授权范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LogicExecutionAccessTest {

	/** 验证令牌缩权和身份不匹配均不会回退到账号全量权限。 */
	@Test
	void usesRequestGrantOnly() {
		var roles = mock(RoleAdmissionLookup.class);
		var provider = mock(AuthorizationDataProvider.class);
		var authorization = mock(AuthorizationService.class);
		var access = new LogicExecutionAccess(roles, provider, authorization);
		var actor = new AuthenticatedIdentity("issuer", "alice", "Alice");
		var other = new AuthenticatedIdentity("issuer", "bob", "Bob");
		var limited = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("logic:function:read"), Map.of(), Map.of());
		var enabled = new EffectiveAuthorizationDTO(actor, Set.of(),
				Set.of("logic:function:read", "logic:function:execute"), Map.of(), Map.of());
		when(authorization.currentAuthorization()).thenReturn(limited, enabled);
		var previous = RequestContextHolder.getRequestAttributes();
		var request = new ServletRequestAttributes(new MockHttpServletRequest());
		RequestContextHolder.setRequestAttributes(request);
		try {
			assertThatThrownBy(() -> access.requireExecution(actor)).isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> access.requireExecution(other)).isInstanceOf(BusinessException.class);
			assertThat(access.requireExecution(actor)).matches("owner-v1-[a-f0-9]{64}");
			verifyNoInteractions(roles, provider);
		}
		finally {
			RequestContextHolder.setRequestAttributes(previous);
			request.requestCompleted();
		}
	}

}
