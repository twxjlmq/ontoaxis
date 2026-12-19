package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.repository.impl.JooqSavedObjectSetRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 保存的集合必须按本人、固定类型、确切版本和最新成员权限读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class SavedObjectSetServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqSavedObjectSetRepository sets = mock(JooqSavedObjectSetRepository.class);

	private final ObjectExplorerService explorer = mock(ObjectExplorerService.class);

	private final SavedObjectSetService service = new SavedObjectSetService(sets, explorer,
			mock(JooqObjectTypeRepository.class), List.of());

	private final String member = UUID.randomUUID().toString();

	private final ObjectQueryDTO query = new ObjectQueryDTO("", List.of(), "", false, 1, 20);

	private final ObjectSetSummaryDTO current = new ObjectSetSummaryDTO("set", "type", "对象清单", "", "STATIC", 1, null);

	/** 原成员全部删除后，读取指定历史版本仍显式限定空集，不能回退全部对象。 */
	@Test
	void emptyFixedSelectionDoesNotExpand() {
		var ids = List.of(member);
		when(sets.detail(actor, "set", 1)).thenReturn(new SavedObjectSetDTO(current, null, ids));
		when(explorer.visibleMembers(actor, "type", ids)).thenReturn(List.of());
		var result = service.detail(actor, "set", 1);
		assertThat(result.ids()).isEmpty();
		assertThat(result.query().expression())
			.containsExactly(new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), List.of()));
		verify(explorer).visibleMembers(actor, "type", ids);
		verify(sets, never()).detail(actor, "set", 0);
	}

	/** 不能将固定成员嵌在动态查询中，也不能把遗漏成员的选择作为完整清单持久化。 */
	@Test
	void rejectsMixedOrInvalidMembership() {
		var dynamic = new ObjectSetSummaryDTO("", "type", "动态", "", "DYNAMIC", 0, null);
		var fixed = new ObjectSetSummaryDTO("", "type", "固定", "", "STATIC", 0, null);
		var step = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), List.of(member));
		var mixed = new ObjectQueryDTO("", List.of(), "", false, 1, 20, List.of(step), "");
		assertThatThrownBy(() -> service.save(actor, new SavedObjectSetDTO(dynamic, mixed, List.of())))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.save(actor, new SavedObjectSetDTO(fixed, query, List.of(member))))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.save(actor, new SavedObjectSetDTO(fixed, query, List.of(member, member))))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(sets);
	}

	/** 修改不能替换原集合的所属类型。 */
	@Test
	void rejectsTypeChange() {
		when(sets.detail(actor, "set", 0)).thenReturn(new SavedObjectSetDTO(current, null, List.of(member)));
		var other = new ObjectSetSummaryDTO("set", "other", "对象清单", "", "STATIC", 1, null);
		assertThatThrownBy(() -> service.save(actor, new SavedObjectSetDTO(other, query, List.of(member))))
			.isInstanceOf(BusinessException.class);
		verify(sets, never()).save(any(), any());
	}

	/** 旧版本依然要通过当前可见属性检查。 */
	@Test
	void rejectsHiddenHistoricalField() {
		var dynamic = new ObjectSetSummaryDTO("set", "type", "动态", "", "DYNAMIC", 1, null);
		when(sets.detail(actor, "set", 1)).thenReturn(new SavedObjectSetDTO(dynamic, query, List.of()));
		when(explorer.savedQuery(actor, "type", query))
			.thenThrow(new BusinessException(422, "INVALID_OBJECT_QUERY", "字段已隐藏"));
		assertThatThrownBy(() -> service.detail(actor, "set", 1)).isInstanceOf(BusinessException.class);
	}

}
