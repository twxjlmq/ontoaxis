package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphViewDTO;
import io.ontoaxis.object.repository.impl.JooqGraphQueryRepository;
import io.ontoaxis.object.repository.impl.JooqGraphViewRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 个人关系图视图的输入约束、范围复核和过期配置处理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class GraphViewServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final GraphQueryService queries = mock(GraphQueryService.class);

	private final JooqGraphViewRepository repository = mock(JooqGraphViewRepository.class);

	private final JooqGraphQueryRepository paths = mock(JooqGraphQueryRepository.class);

	private final GraphViewService service = new GraphViewService(queries, repository, paths,
			mock(ObjectSecurityService.class));

	private final GraphQueryDTO query = new GraphQueryDTO(UUID.randomUUID().toString(),
			List.of(UUID.randomUUID().toString()), List.of(false), 2, 20, "客户", "");

	private final GraphViewDTO saved = new GraphViewDTO("id", "客户关系", query, true, null);

	/** 只在授权后保存原查询及展示方式。 */
	@Test
	void validatesBeforeSaving() {
		when(repository.create(actor, saved.name(), query, true)).thenReturn(saved);
		assertThat(service.create(actor, " 客户关系 ", query, true)).isEqualTo(saved);
		var order = inOrder(queries, repository);
		order.verify(queries).validate(actor, query);
		order.verify(repository).create(actor, saved.name(), query, true);
	}

	/** 选择具体终点时不能携带标题过滤，视图重开时使用规范的标识。 */
	@Test
	void requiresOneTargetModeAndNormalizesIdentifiers() {
		String target = UUID.randomUUID().toString();
		var mixed = new GraphQueryDTO(query.startId(), query.linkTypeIds(), query.reverse(), 2, 20, "客户", target);
		assertThatThrownBy(() -> service.create(actor, saved.name(), mixed, false))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("不能同时");
		verifyNoInteractions(queries, repository);
		var upper = new GraphQueryDTO(query.startId().toUpperCase(),
				List.of(query.linkTypeIds().getFirst().toUpperCase()), query.reverse(), 2, 20, "",
				target.toUpperCase());
		var expected = new GraphQueryDTO(query.startId(), query.linkTypeIds(), query.reverse(), 2, 20, "", target);
		when(repository.create(actor, saved.name(), expected, false)).thenReturn(saved);
		service.create(actor, saved.name(), upper, false);
		verify(queries).validate(actor, expected);
		verify(repository).create(actor, saved.name(), expected, false);
	}

	/** 不允许保存无法使用的路径，也不允许将空名或越界名称留给数据库处理。 */
	@Test
	void rejectsBadNamesAndUnavailablePaths() {
		for (var name : List.of("   ", "无效\0名称", "长".repeat(81))) {
			assertThatThrownBy(() -> service.create(actor, name, query, false)).isInstanceOf(BusinessException.class);
		}
		verifyNoInteractions(queries);
		var denied = new BusinessException(403, "FORBIDDEN", "当前路径不可访问");
		doThrow(denied).when(queries).validate(actor, query);
		assertThatThrownBy(() -> service.create(actor, saved.name(), query, false)).isSameAs(denied);
		verifyNoInteractions(repository);
	}

	/** 旧路径失效保留清理入口并隐藏业务条件，其余有效路径仍可读取。 */
	@Test
	void rechecksEachSavedQuery() {
		var hidden = new GraphQueryDTO(query.startId(), List.of("hidden"), List.of(true), 1, 20);
		var unavailable = new GraphViewDTO("missing", "旧客户", hidden, false, null);
		var views = List.of(unavailable, saved);
		when(repository.list(actor, query.startId())).thenReturn(views);
		when(paths.accessibleViews(actor, query.startId(), views, java.util.Map.of())).thenReturn(Set.of(saved.id()));
		assertThat(service.list(actor, query.startId()))
			.containsExactly(new GraphViewDTO(unavailable.id(), unavailable.name(), null, false, null), saved);
		verify(paths).accessibleViews(actor, query.startId(), views, java.util.Map.of());
		verifyNoInteractions(queries);
	}

	/** 查询服务异常不能表现为空列表。 */
	@Test
	void propagatesStorageFailures() {
		when(repository.list(actor, query.startId())).thenReturn(List.of(saved));
		var outage = new BusinessException(503, "UNAVAILABLE", "存储服务不可用");
		when(paths.accessibleViews(actor, query.startId(), List.of(saved), java.util.Map.of())).thenThrow(outage);
		assertThatThrownBy(() -> service.list(actor, query.startId())).isSameAs(outage);
	}

	/** 允许按所有权清理已过期的配置，无需访问原业务数据。 */
	@Test
	void deletesWithoutReadingGraphData() {
		service.delete(actor, saved.id());
		verify(repository).delete(actor, saved.id());
		verifyNoInteractions(queries);
	}

}
