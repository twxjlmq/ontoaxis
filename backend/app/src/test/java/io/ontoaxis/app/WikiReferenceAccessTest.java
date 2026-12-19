package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;

import io.ontoaxis.app.integration.CurrentWikiReferences;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 知识反查遵守原业务入口的依赖权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WikiReferenceAccessTest {

	@Test
	void deniedWithoutInstanceRead() {
		var actor = new AuthenticatedIdentity("local", "subject", "operator");
		var authorization = mock(AuthorizationService.class);
		when(authorization.currentAuthorization()).thenReturn(new EffectiveAuthorizationDTO(actor, Set.of(),
				Set.of("object:type:read", "object:link:read", "object:action:read"), Map.of(), Map.of()));
		var links = mock(LinkTypeReader.class);
		var actions = mock(ActionTypeReader.class);
		var references = new CurrentWikiReferences(authorization, mock(ObjectEventFeed.class), links, actions,
				mock(LogicCatalogReader.class));
		assertThat(references.canRead(actor, new WikiReferenceDTO("LINK", "link", ""))).isFalse();
		assertThat(references.canRead(actor, new WikiReferenceDTO("ACTION", "action", ""))).isFalse();
		verifyNoInteractions(links, actions);
	}

}
