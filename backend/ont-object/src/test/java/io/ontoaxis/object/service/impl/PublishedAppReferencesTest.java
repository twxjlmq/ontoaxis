package io.ontoaxis.object.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.repository.impl.JooqActionTypeRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.PublishedAppReferences;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 删除本体资源时须在获取目标行后复核外部引用，阻止应用生效后仍被删除。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class PublishedAppReferencesTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final PublishedAppReferences references = mock(PublishedAppReferences.class);

	/**
	 * 外部应用引用会保留对象类型及其已有数据集引用。
	 */
	@Test
	void keepsPublishedType() {
		var repository = mock(JooqObjectTypeRepository.class);
		var datasets = mock(DatasetService.class);
		var types = new ObjectTypeService(repository, mock(ObjectMappingService.class),
				mock(ObjectTypePublicationService.class), datasets, references);
		when(repository.lockStatus(actor, "type")).thenReturn("EXPERIMENTAL");
		when(repository.references(actor, "type")).thenReturn(List.of());
		when(references.usesObjectType(actor, "type")).thenReturn(true);
		assertThatThrownBy(() -> types.delete(actor, "type", 1)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("已发布应用");
		var checks = inOrder(repository, references);
		checks.verify(repository).lockStatus(actor, "type");
		checks.verify(repository).references(actor, "type");
		checks.verify(references).usesObjectType(actor, "type");
		checks.verifyNoMoreInteractions();
		verifyNoInteractions(datasets);
	}

	/**
	 * 动作删除与发布预留共享同一动作行边界。
	 */
	@Test
	void keepsPublishedAction() {
		var repository = mock(JooqActionTypeRepository.class);
		var actions = new ActionTypeService(repository, mock(ActionMutationService.class), references,
				mock(ObjectSecurityService.class));
		when(references.usesAction(actor, "action")).thenReturn(true);
		assertThatThrownBy(() -> actions.delete(actor, "action", 1)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("已发布应用");
		var checks = inOrder(repository, references);
		checks.verify(repository).loadActionType(actor, "action", true);
		checks.verify(references).usesAction(actor, "action");
		checks.verifyNoMoreInteractions();
	}

}
