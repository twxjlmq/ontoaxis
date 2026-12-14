package io.ontoaxis.app;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.basic.dto.WriteMetadataDTO;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * 为直接业务及协议绑定测试显式提供审计事实，不授予功能权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
abstract class BusinessWriteFixtures {

	private BusinessWriteFixtures() {
	}

	static WriteMetadataDTO metadata() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		var actor = authentication != null && authentication.getPrincipal() instanceof OidcUser user
				? AuthenticatedIdentity.fromOidcUser(user)
				: new AuthenticatedIdentity("https://idp.invalid/realms/test", "test-actor", "test-actor");
		return new WriteMetadataDTO(actor, null);
	}

	static AuthorizationMetadataContext bindingContext() {
		return new AuthorizationMetadataContext() {
			@Override
			public AuthorizationMetadataDTO requireCurrent() {
				return new AuthorizationMetadataDTO(metadata().actor(), null, null, false);
			}

			@Override
			public AuthorizationMetadataDTO requireMatchingTarget(String id) {
				return new AuthorizationMetadataDTO(metadata().actor(), id, null, false);
			}
		};
	}

}
