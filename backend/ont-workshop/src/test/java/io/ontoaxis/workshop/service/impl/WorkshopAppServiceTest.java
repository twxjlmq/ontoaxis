package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.object.service.PublicationTargets;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.repository.impl.JooqWorkshopAppRepository;
import io.ontoaxis.workshop.vo.WorkshopDefinitionVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 校验应用工作定义、发布、回退、隔离及存储不可用时的错误。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkshopAppServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "所有人");

	private final JooqWorkshopAppRepository repository = mock(JooqWorkshopAppRepository.class);

	private final WorkshopBindingService bindings = mock(WorkshopBindingService.class);

	private final PublicationTargets targets = mock(PublicationTargets.class);

	private final WorkshopAppService apps = new WorkshopAppService(repository, bindings, targets);

	private final WorkshopDefinitionDTO draft = new WorkshopDefinitionDTO("订单", "", List.of(),
			List.of(new WorkshopPageDTO("page", "订单", List.of())));

	private final WorkshopSummaryDTO summary = new WorkshopSummaryDTO("app", "订单", "", 4, 2, true, null);

	/**
	 * 预留时若目标已被删除，不能写入新快照。
	 */
	@Test
	void refusesConcurrentDeletion() {
		var variable = new WorkshopVariableDTO("source", "订单", "OBJECT_SET", "type", "");
		var action = new WorkshopWidgetDTO("edit", "修改", "ACTION", "source", List.of(), "", "action", 3, Map.of());
		var section = new WorkshopSectionDTO("section", "操作", 1, List.of(action));
		var definition = new WorkshopDefinitionDTO("订单", "", List.of(variable), withSections(List.of(section)).pages());
		when(repository.getDraft(actor, "app")).thenReturn(new WorkshopDetailDTO(summary, definition));
		doThrow(new BusinessException(409, "PUBLICATION_TARGET_CHANGED", "目标已删除")).when(targets)
			.reserve(actor, Set.of("action"), Set.of("type"));
		assertThatThrownBy(() -> apps.publish(actor, "app", 4)).hasMessage("目标已删除");
		var calls = inOrder(repository, bindings, targets);
		calls.verify(repository).getDraft(actor, "app");
		verifyNoInteractions(bindings);
		calls.verify(targets).reserve(actor, Set.of("action"), Set.of("type"));
		calls.verifyNoMoreInteractions();
	}

	/**
	 * 同一份定义在接口和数据库中必须可逆，拒绝客户端附带的额外字段。
	 */
	@Test
	void strictDefinition() {
		var mapper = new JsonMapper();
		var populated = withSections(List.of(section("header", 1)));
		var json = mapper.writeValueAsString(WorkshopDefinitionVO.from(populated));
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(populated);
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(populated);
		assertThatThrownBy(() -> mapper.readValue(json.substring(0, json.length() - 1) + ",\"subject\":\"other\"}",
				WorkshopDefinitionVO.class))
			.isInstanceOf(RuntimeException.class);
	}

	/**
	 * 同一应用里的标识不能重用，总数限制跨分区生效。
	 */
	@Test
	void rejectsDuplicateIdsAndOversizedDraft() {
		var collision = withSections(List.of(section("page", 1)));
		var tooMany = withSections(List.of(section("top", 50), section("bottom", 51)));
		assertThatThrownBy(() -> apps.create(actor, 0, collision)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("标识");
		assertThatThrownBy(() -> apps.create(actor, 0, tooMany)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("100");
		verifyNoInteractions(repository, bindings);
	}

	/**
	 * 结构约束在草稿阶段即生效，避免集合类型保存实例或使用无效标量。
	 */
	@Test
	void rejectsInvalidVariableValues() {
		for (var variable : List.of(new WorkshopVariableDTO("orders", "订单", "OBJECT_SET", "type", "[{}]"),
				new WorkshopVariableDTO("n", "数目", "NUMBER", "", "NaN"),
				new WorkshopVariableDTO("flag", "布尔", "BOOLEAN", "", "1"),
				new WorkshopVariableDTO("code", "编号", "STRING", "type", "x"))) {
			var invalid = new WorkshopDefinitionDTO("应用", "", List.of(variable), draft.pages());
			assertThatThrownBy(() -> apps.create(actor, 0, invalid)).isInstanceOf(BusinessException.class);
		}
		verifyNoInteractions(repository, bindings);
	}

	/**
	 * 过期版本不能借复制、删除、回退覆盖新内容，未改变的草稿也不会推进版本号。
	 */
	@Test
	void rejectsStaleVersions() {
		var original = new WorkshopDetailDTO(summary, draft);
		when(repository.getDraft(actor, "app")).thenReturn(original);
		assertThat(apps.update(actor, "app", 4, draft)).isSameAs(original);
		assertThatThrownBy(() -> apps.copy(actor, "app", 3)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> apps.delete(actor, "app", 3)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> apps.publish(actor, "app", 3)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> apps.rollback(actor, "app", 3, 1)).isInstanceOf(BusinessException.class);
		verify(repository, org.mockito.Mockito.times(5)).getDraft(actor, "app");
		verifyNoMoreInteractions(repository);
		verifyNoInteractions(bindings);
	}

	/**
	 * 依赖失效时阻断发布。
	 */
	@Test
	void refusesInaccessibleBinding() {
		when(repository.getDraft(actor, "app")).thenReturn(new WorkshopDetailDTO(summary, draft));
		doThrow(new BusinessException(403, "DENIED", "绑定已失效")).when(bindings).validate(actor, draft);
		assertThatThrownBy(() -> apps.publish(actor, "app", 4)).isInstanceOf(BusinessException.class);
		verify(repository).getDraft(actor, "app");
		verifyNoMoreInteractions(repository);
	}

	/**
	 * 回退重新校验历史快照，发布后保留当前工作定义。
	 */
	@Test
	void rollsBackByRepublishingWithoutChangingDraft() {
		var history = new WorkshopDefinitionDTO("历史订单", "", List.of(), draft.pages());
		var current = new WorkshopDetailDTO(summary, draft);
		var previous = new WorkshopDetailDTO(new WorkshopSummaryDTO("app", "历史订单", "", 2, 1, false, null), history);
		when(repository.getDraft(actor, "app")).thenReturn(current);
		when(repository.getRelease(actor, "app", 1)).thenReturn(previous);
		assertThat(apps.rollback(actor, "app", 4, 1).definition()).isEqualTo(draft);
		var calls = inOrder(repository, bindings, targets);
		calls.verify(repository).getDraft(actor, "app");
		calls.verify(repository).getRelease(actor, "app", 1);
		calls.verify(targets).reserve(actor, Set.of(), Set.of());
		calls.verify(bindings).validate(actor, history);
		calls.verify(repository).publish(actor, summary, history, 1);
		calls.verify(repository).getDraft(actor, "app");
		calls.verifyNoMoreInteractions();
	}

	/**
	 * 运行读取只查询当前发布，不回退至草稿。
	 */
	@Test
	void resolvesCurrentReleaseOnly() {
		when(repository.getRelease(actor, "app", 0)).thenThrow(new BusinessException(404, "MISSING", "未发布"));
		assertThatThrownBy(() -> apps.loadPublishedApp(actor, "app")).hasMessage("未发布");
		verify(repository).getRelease(actor, "app", 0);
		verifyNoMoreInteractions(repository);
	}

	/**
	 * 未装配业务库时请求明确失败，不能将查询伪装成空列表。
	 */
	@Test
	void failsClosedWithoutBusinessStorage() {
		var unavailable = new JooqWorkshopAppRepository(Optional.empty(), mock(ResourceAuditService.class));
		assertThatThrownBy(() -> unavailable.findApps(actor, "", 1, 20)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("存储不可用");
	}

	/**
	 * @param sections 测试分区
	 * @return 单页定义
	 */
	private WorkshopDefinitionDTO withSections(List<WorkshopSectionDTO> sections) {
		return new WorkshopDefinitionDTO("应用", "", List.of(), List.of(new WorkshopPageDTO("page", "首页", sections)));
	}

	/**
	 * @param id 分区标识
	 * @param count 文本组件数量
	 * @return 有唯一组件标识的分区
	 */
	private WorkshopSectionDTO section(String id, int count) {
		var widgets = IntStream.range(0, count)
			.mapToObj(i -> new WorkshopWidgetDTO(id + i, "内容", "TEXT", "", List.of(), "文本", "", 0, Map.of()))
			.toList();
		return new WorkshopSectionDTO(id, "分区", 1, widgets);
	}

}
