package io.ontoaxis.app;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.security.context.CheckedEntryContext;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.system.dto.WriteMetadataDTO;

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

	static CheckedEntryContext bindingContext() {
		return new CheckedEntryContext() {
			@Override
			public CheckedEntryDTO current() {
				return new CheckedEntryDTO(metadata().actor(), null, null, false);
			}

			@Override
			public CheckedEntryDTO currentFor(String id) {
				return new CheckedEntryDTO(metadata().actor(), id, null, false);
			}
		};
	}

}
