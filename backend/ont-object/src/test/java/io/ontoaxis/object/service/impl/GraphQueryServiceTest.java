package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.config.GraphProperties;
import io.ontoaxis.object.dto.GraphNodeDTO;
import io.ontoaxis.object.dto.GraphPathDTO;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphTraversalDTO;
import io.ontoaxis.object.integration.Neo4jProjectionClient;
import io.ontoaxis.object.repository.impl.JooqGraphProjectionRepository;
import io.ontoaxis.object.repository.impl.JooqGraphQueryRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 受限路径校验、端点筛选和候选资源上限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class GraphQueryServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqGraphQueryRepository repository = mock(JooqGraphQueryRepository.class);

	private final JooqGraphProjectionRepository projection = mock(JooqGraphProjectionRepository.class);

	private final Neo4jProjectionClient graph = mock(Neo4jProjectionClient.class);

	private final GraphProperties settings = new GraphProperties(true, "", "", "", "", 100, 4, 5);

	private final GraphQueryService queries = new GraphQueryService(settings,
			new GraphSnapshotService(repository, projection, settings, mock(ObjectSecurityService.class)), graph);

	private final UUID start = UUID.randomUUID();

	private final UUID link = UUID.randomUUID();

	private final GraphQueryDTO query = new GraphQueryDTO(start.toString(), List.of(link.toString()), List.of(false), 2,
			1, " abc ", "");

	private final GraphTraversalDTO traversal = new GraphTraversalDTO(start, List.of(link), List.of("type", "type"),
			List.of(false), 1L, null);

	/** 筛选和去重先于分页，同一终点选择按边标识排序的第一条路径。 */
	@Test
	void filtersBeforeCountingAndPaging() {
		var chosen = path("b", "ABC-2", "2");
		when(repository.validate(actor, query, null, null, java.util.Map.of())).thenReturn(traversal);
		when(repository.paths(actor, traversal, null, java.util.Map.of()))
			.thenReturn(List.of(path("c", "AAA", "1"), path("b", "ABC-2", "3"), chosen, path("a", "ABC-1", "4")));
		var result = queries.query(actor, query);
		assertThat(result.plan()).isEqualTo("POSTGRESQL");
		assertThat(result.total()).isEqualTo(2);
		assertThat(result.paths()).containsExactly(chosen);
		verifyNoInteractions(projection, graph);
	}

	/** 不匹配搜索词的路径也占用候选预算，超限禁止返回部分结果。 */
	@Test
	void rejectsOversizedCandidateSetsBeforeFiltering() {
		when(repository.validate(actor, query, null, null, java.util.Map.of())).thenReturn(traversal);
		when(repository.paths(actor, traversal, null, java.util.Map.of()))
			.thenReturn(java.util.Collections.nCopies(5, path("a", "其他对象", "1")));
		assertThatThrownBy(() -> queries.query(actor, query)).isInstanceOfSatisfying(BusinessException.class,
				failure -> assertThat(failure.code()).isEqualTo("GRAPH_LIMIT"));
		verifyNoInteractions(projection, graph);
	}

	/** 非 HTTP 调用同样检查跳数、方向数、关键词和目标标识。 */
	@Test
	void rejectsInvalidDirectCalls() {
		String id = start.toString();
		var links = query.linkTypeIds();
		for (var invalid : List.of(new GraphQueryDTO(id, List.of(), List.of(), 1, 10),
				new GraphQueryDTO(id, links, List.of(true, false), 1, 10),
				new GraphQueryDTO(id, java.util.Collections.nCopies(4, link.toString()),
						java.util.Collections.nCopies(4, true), 1, 10),
				new GraphQueryDTO(id, links, query.reverse(), 1, 10, "x".repeat(129), ""),
				new GraphQueryDTO(id, links, query.reverse(), 1, 10, "", "bad-id"))) {
			assertThatThrownBy(() -> queries.query(actor, invalid)).isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> queries.validate(actor, invalid)).isInstanceOf(BusinessException.class);
		}
		verifyNoInteractions(repository, projection, graph);
	}

	private GraphPathDTO path(String id, String title, String edge) {
		return new GraphPathDTO(
				List.of(new GraphNodeDTO(start.toString(), "type", "起点"), new GraphNodeDTO(id, "type", title)),
				List.of(edge));
	}

}
