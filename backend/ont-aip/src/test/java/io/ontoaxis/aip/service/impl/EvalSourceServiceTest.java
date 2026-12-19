package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.EvalSourceDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.SavedObjectSetReader;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 集合样本固定身份、权限、映射、值与查询边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalSourceServiceTest {

	private static final String SET = "adc8a1cd-6a05-4e0e-b464-c1b95acbe4c9";

	private static final Map<String, String> BINDINGS = Map.of("question", "issue");

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "person", "本人");

	private final AgentAccess access = mock(AgentAccess.class);

	private final SavedObjectSetReader sets = mock(SavedObjectSetReader.class);

	private final ObjectInstanceReader objects = mock(ObjectInstanceReader.class);

	private final EvalSourceService service = new EvalSourceService(access, sets, objects);

	/** 保留原有过滤和排序，持久化的映射里不能包含样本值。 */
	@Test
	void pinsVisibleSampleAndRejectsChanges() {
		var original = instance("id", "样本正文", "期望正文");
		read(original);
		var source = service.preview(actor, SET, 2, BINDINGS, "answer", 1).getFirst();
		assertThat(new JsonMapper().writeValueAsString(source)).doesNotContain("样本正文", "期望正文");
		var resolved = service.resolve(actor, source);
		assertThat(resolved.inputs()).containsEntry("question", "样本正文");
		assertThat(resolved.expected()).isEqualTo("期望正文");
		for (var replacement : List.of(instance("other", "样本正文", "期望正文"), instance("id", "更改", "期望正文"),
				instance("id", "样本正文", "更改"))) {
			read(replacement);
			assertThatThrownBy(() -> service.resolve(actor, source)).isInstanceOfSatisfying(BusinessException.class,
					ex -> assertThat(ex.code()).isEqualTo("EVAL_SOURCE_CHANGED"));
		}
		read(original);
		var remapped = new EvalSourceDTO(SET, 2, Map.of("question", "other"), "answer", 1, source.fingerprint());
		assertThatThrownBy(() -> service.resolve(actor, remapped)).isInstanceOfSatisfying(BusinessException.class,
				ex -> assertThat(ex.status()).isEqualTo(409));
	}

	/** 隐藏属性、伪造业务主键和空值拒绝，未映射预期时留给手工填写。 */
	@Test
	void readsOnlyVisibleProperties() {
		read(instance("id", "样本", ""));
		var row = service.preview(actor, SET, 2, BINDINGS, "", 1).getFirst();
		assertThat(service.resolve(actor, row).expected()).isEmpty();
		for (String property : List.of("businessKey", "hidden", "answer"))
			assertThatThrownBy(() -> service.preview(actor, SET, 2, BINDINGS, property, 1)).isInstanceOfSatisfying(
					BusinessException.class, ex -> assertThat(ex.code()).isEqualTo("EVAL_SOURCE_PROPERTY"));
		doThrow(new BusinessException(403, "DENIED", "已撤权")).when(access)
			.require(actor, "object:set:read", "object:type:read", "object:instance:read");
		assertThatThrownBy(() -> service.resolve(actor, row)).isInstanceOfSatisfying(BusinessException.class,
				ex -> assertThat(ex.status()).isEqualTo(403));
	}

	/** 不允许传入最新版别名或越界数量。 */
	@Test
	void checksScopeBeforeReading() {
		assertThatThrownBy(() -> service.preview(actor, SET, 0, BINDINGS, "", 1)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.preview(actor, SET, 2, BINDINGS, "", 9)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(sets, objects);
	}

	/** 第一个模型响应后撤销集合读取权限，第二步不得把旧样本再次发出。 */
	@Test
	void stopsSecondModelAfterRevocation() {
		checkSecondModel(() -> doThrow(new BusinessException(403, "DENIED", "已撤权")).when(access)
			.require(actor, "object:set:read", "object:type:read", "object:instance:read"), "DENIED");
	}

	/** 第一轮结束时样本内容变化，必须按原指纹拒绝后续请求。 */
	@Test
	void stopsSecondModelAfterSampleChange() {
		checkSecondModel(() -> read(instance("id", "更改", "期望")), "EVAL_SOURCE_CHANGED");
	}

	/** 成功退出后再改变对象不应影响作用域之外的调用。 */
	@Test
	void releasesScopeAfterSuccess() {
		read(instance("id", "问题", "期望"));
		var source = service.preview(actor, SET, 2, BINDINGS, "answer", 1).getFirst();
		EvalSourceScope.call(service, actor, source, () -> {
			EvalSourceScope.recheck();
			return true;
		});
		read(instance("id", "更改", "期望"));
		assertThatCode(EvalSourceScope::recheck).doesNotThrowAnyException();
	}

	/** 通过真实的函数执行器和集合校验服务验证，模型桩在第一次响应期间修改样本或权限。 */
	private void checkSecondModel(Runnable change, String expectedCode) {
		read(instance("id", "问题", "期望"));
		var source = service.preview(actor, SET, 2, BINDINGS, "answer", 1).getFirst();
		var inputs = service.resolve(actor, source).inputs();
		var gateway = mock(TextModelGateway.class);
		var executor = new AiLogicExecutor(access, gateway, mock(), mock(), mock(), mock(), mock(), mock(), mock());
		var calls = new AtomicInteger();
		when(gateway.open("provider", 1, "model", "答复")).thenReturn(values -> {
			assertThat(values).isEqualTo(inputs);
			if (calls.incrementAndGet() == 1)
				change.run();
			return "结果";
		});
		var first = new AiLogicBlockDTO("first", "LLM", "答复", "provider", 1, "model", Map.of("question", "question"));
		var second = new AiLogicBlockDTO("second", "LLM", "答复", "provider", 1, "model", Map.of("question", "question"));
		var program = new AiLogicDefinitionDTO("测试", "", List.of("question"), List.of(first, second), "second",
				"STRING");
		var trace = new AgentRunTrace();
		assertThatThrownBy(() -> EvalSourceScope.call(service, actor, source,
				() -> executor.executeDefinition(actor, program, inputs, () -> {
				}, trace, "evaluation")))
			.isInstanceOfSatisfying(BusinessException.class,
					failure -> assertThat(failure.code()).isEqualTo(expectedCode));
		assertThat(calls.get()).isOne();
		assertThat(trace.snapshot()).filteredOn(span -> "MODEL".equals(span.kind())).hasSize(1);
		assertThat(trace.snapshot())
			.anyMatch(span -> "second".equals(span.name()) && expectedCode.equals(span.errorCode()));
		// 同一线程随后执行普通函数，不应继承失败评估的集合范围。
		assertThat(executor.executeDefinition(actor, program, inputs, () -> {
		}).value()).isEqualTo("结果");
		assertThat(calls.get()).isEqualTo(3);
	}

	private ObjectInstanceDTO instance(String id, String issue, String answer) {
		return new ObjectInstanceDTO(id, "主键", "标题", Map.of("issue", issue, "answer", answer, "other", issue), 1, "run",
				3, false, null);
	}

	private void read(ObjectInstanceDTO item) {
		var summary = new ObjectSetSummaryDTO(SET, "ticket", "工单", "", "DYNAMIC", 2, null);
		var query = new ObjectQueryDTO("open", List.of(), "issue", true, 1, 20);
		when(sets.detail(actor, SET, 2)).thenReturn(new SavedObjectSetDTO(summary, query, List.of()));
		when(objects.query(actor, "ticket", new ObjectQueryDTO("open", List.of(), "issue", true, 1, 1)))
			.thenReturn(new AccessPage<>(List.of(item), 1));
	}

}
