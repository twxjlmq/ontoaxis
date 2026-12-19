package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectFieldImpactDTO;
import io.ontoaxis.object.repository.impl.JooqObjectLineageRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 类型、关联、同步和集合读取权限互相独立，结果受调用方限额约束。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectLineageProviderTest {

	private final JooqObjectLineageRepository repository = mock(JooqObjectLineageRepository.class);

	private final DatasetService datasetService = mock(DatasetService.class);

	private final ObjectLineageProvider provider = new ObjectLineageProvider(repository, datasetService);

	private final String datasetId = "a1b2c3d4-1111-2222-3333-000000000001";

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	/**
	 * 同一修订的多个字段只需一次列授权与一次下游查询。
	 */
	@Test
	void queriesAllAuthorizedColumnsTogetherForTheExactRevision() {
		when(datasetService.columns(actor, datasetId, 3)).thenReturn(
				List.of(new DatasetColumnDTO("key", "BIGINT", ""), new DatasetColumnDTO("Label", "VARCHAR", "")));
		var impacts = List.of(new ObjectFieldImpactDTO("key", "Order", 7, "id"),
				new ObjectFieldImpactDTO("Label", "Order", 7, "title"));
		when(repository.findFieldImpacts(actor, datasetId, 3, List.of("key", "Label"))).thenReturn(impacts);
		assertThat(provider.fieldImpacts(actor, datasetId.toUpperCase(java.util.Locale.ROOT), 3)).isEqualTo(impacts);
		verify(datasetService).columns(actor, datasetId, 3);
		verify(repository).findFieldImpacts(actor, datasetId, 3, List.of("key", "Label"));
		verifyNoMoreInteractions(datasetService, repository);
	}

	/**
	 * 撤权、未知修订和无可见列均不允许继续查询映射。
	 */
	@Test
	void cannotProbeMappingsWithoutAccessToPublishedColumns() {
		var denied = new BusinessException(404, "DATASET_MISSING", "数据集或版本不存在");
		when(datasetService.columns(actor, datasetId, 3)).thenThrow(denied);
		when(datasetService.columns(actor, datasetId, 2)).thenReturn(List.of());
		assertThatThrownBy(() -> provider.fieldImpacts(actor, datasetId, 3)).isSameAs(denied);
		assertThatThrownBy(() -> provider.fieldImpacts(actor, datasetId, 0)).isInstanceOf(BusinessException.class);
		assertThat(provider.fieldImpacts(actor, datasetId, 2)).isEmpty();
		verifyNoInteractions(repository);
	}

	/**
	 * 不读取未授权的类型、关联端点或数据集。
	 */
	@Test
	void requiresTypeAndEndpointAccess() {
		assertThat(provider.nodes(actor, Set.of("object:action:read"), 3)).isEmpty();
		verifyNoInteractions(repository);
		provider.nodes(actor, Set.of("object:type:read", "object:link:read", "object:set:read", "object:sync:read"), 3);
		verify(repository).types(actor, false, 3);
		verify(repository).sync(actor, false, false, 3);
		verifyNoMoreInteractions(repository);
	}

	/**
	 * 达到预算后不再查询后续资源。
	 */
	@Test
	void respectsProviderLimit() {
		var type = new LineageNodeDTO("OBJECT", "order", "订单", 1, "ACTIVE", List.of());
		when(repository.types(actor, true, 1)).thenReturn(List.of(type));
		assertThat(provider.nodes(actor,
				Set.of("object:type:read", "object:instance:read", "object:link:read", "dataset:definition:read"), 1))
			.containsExactly(type);
		verify(repository).types(actor, true, 1);
		verifyNoMoreInteractions(repository);
	}

}
