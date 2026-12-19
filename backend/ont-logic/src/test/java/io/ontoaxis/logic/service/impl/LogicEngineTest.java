package io.ontoaxis.logic.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.logic.config.LogicProperties;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicAssertionDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicStepDTO;
import io.ontoaxis.logic.dto.LogicTestDTO;
import io.ontoaxis.logic.security.LogicExecutionAccess;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.service.ObjectSetReader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 函数计算语义、断言隔离及资源约束。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LogicEngineTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final ObjectSetReader reader = mock(ObjectSetReader.class);

	private final LogicEngine engine = new LogicEngine(new LogicProperties(2000, 16, 1000, 100000, 1), this.reader);

	/**
	 * 延期计算须正确跨过闰日，已发布执行不回传中间步骤。
	 */
	@Test
	void evaluatesDelayAndRiskWithOptionalSteps() {
		LogicDefinitionDTO definition = new LogicDefinitionDTO("risk", "风险", "",
				List.of(new LogicInputDTO("due", "DATE", ""), new LogicInputDTO("actual", "DATE", "")),
				List.of(block("adjusted", "ADD_DAYS", ref("due"), number("1")),
						block("delay", "DAYS_BETWEEN", ref("adjusted"), ref("actual")),
						block("late", "GTE", ref("delay"), number("3")), block("riskLevel", "IF", ref("late"),
								new LogicArgumentDTO("STRING", "高"), new LogicArgumentDTO("STRING", "低"))),
				"STRING", List.of());
		LogicEvaluationDTO preview = this.engine.evaluate(this.actor, null, definition,
				Map.of("due", "2024-02-28", "actual", "2024-03-03"), true);
		assertThat(preview.steps()).extracting(LogicStepDTO::value).containsExactly("2024-02-29", "3", "true", "高");
		assertThat(preview.steps()).extracting(LogicStepDTO::type)
			.containsExactly("DATE", "NUMBER", "BOOLEAN", "STRING");
		assertThat(preview.value()).isEqualTo("高");
		LogicEvaluationDTO run = this.engine.evaluate(this.actor, null, definition,
				Map.of("due", "2024-02-28", "actual", "2024-03-02"), false);
		assertThat(run.value()).isEqualTo("低");
		assertThat(run.steps()).isEmpty();
	}

	/**
	 * 混合数值文本与 JSON 数值时保持十进制精度，集合筛选保持原顺序和重复项。
	 */
	@Test
	void normalizesCollectionsAndAggregatesExactly() {
		LogicDefinitionDTO definition = definition("NUMBER",
				block("selected", "FILTER_GT", new LogicArgumentDTO("NUMBER_LIST", "[0,\"0.20\",0.10,0.2,-1]"),
						number("0")),
				block("sum", "SUM", ref("selected")), block("size", "COUNT", ref("selected")),
				block("mean", "AVERAGE", ref("selected")), block("rounded", "ROUND", ref("mean"), number("2")));
		LogicEvaluationDTO result = this.engine.evaluate(this.actor, null, definition, Map.of(), true);
		assertThat(result.steps()).extracting(LogicStepDTO::value)
			.containsExactly("[0.2,0.1,0.2]", "0.5", "3", "0.166666666666666667", "0.17");
		LogicDefinitionDTO exact = definition("NUMBER",
				block("x", "SUM", new LogicArgumentDTO("NUMBER_LIST", "[9007199254740993,0.2]")));
		assertThat(this.engine.evaluate(this.actor, null, exact, Map.of(), false).value())
			.isEqualTo("9007199254740993.2");
		LogicDefinitionDTO filtered = definition("STRING_LIST", block("x", "FILTER_EQ",
				new LogicArgumentDTO("STRING_LIST", "[\"a\",\"b\",\"a\"]"), new LogicArgumentDTO("STRING", "a")));
		assertThat(this.engine.evaluate(this.actor, null, filtered, Map.of(), false).value())
			.isEqualTo("[\"a\",\"a\"]");
	}

	/**
	 * 聚合使用顺序匹配的横轴与数值，能引用计算结果，超出双精度安全整数范围的数字仍可精确断言。
	 */
	@Test
	void assemblesChartValuesFromCalculations() {
		String expected = """
				[{"keys":["二月"],"value":"9007199254740993.2"},{"keys":["一月"],"value":"-1.3"}]""";
		LogicDefinitionDTO chart = new LogicDefinitionDTO("trend", "趋势", "",
				List.of(new LogicInputDTO("delta", "NUMBER", "")),
				List.of(block("net", "SUBTRACT", ref("delta"), number("2")),
						block("values", "APPEND_NUMBER", new LogicArgumentDTO("NUMBER_LIST", "[9007199254740993.20]"),
								ref("net")),
						block("trend", "AGGREGATE_2D", new LogicArgumentDTO("STRING_LIST", "[\"二月\",\"一月\"]"),
								ref("values"))),
				"AGGREGATION_2D", List.of(new LogicTestDTO("趋势", Map.of("delta", "0.7"), expected)));
		this.engine.validate(this.actor, chart);
		assertThat(this.engine.test(this.actor, chart)).extracting(LogicAssertionDTO::passed).containsExactly(true);
		assertThat(this.engine.evaluate(this.actor, null, chart, Map.of("delta", "0.7"), false).value())
			.isEqualTo(expected);
	}

	/**
	 * 三维结果按键组合区分同一横轴上的不同系列，空集合保持为空。
	 */
	@Test
	void preservesSegmentedKeysAndEmptyResults() {
		LogicDefinitionDTO chart = definition("AGGREGATION_3D",
				block("data", "AGGREGATE_3D", new LogicArgumentDTO("STRING_LIST", "[\"Q1\",\"Q1\"]"),
						new LogicArgumentDTO("STRING_LIST", "[\"华东\",\"华南\"]"),
						new LogicArgumentDTO("NUMBER_LIST", "[0,12]")));
		LogicEvaluationDTO result = this.engine.evaluate(this.actor, null, chart, Map.of(), true);
		assertThat(result.steps().getFirst().type()).isEqualTo("AGGREGATION_3D");
		assertThat(result.value()).isEqualTo("""
				[{"keys":["Q1","华东"],"value":"0"},{"keys":["Q1","华南"],"value":"12"}]""");
		LogicDefinitionDTO empty = definition("AGGREGATION_2D", block("data", "AGGREGATE_2D",
				new LogicArgumentDTO("STRING_LIST", "[]"), new LogicArgumentDTO("NUMBER_LIST", "[]")));
		assertThat(this.engine.evaluate(this.actor, null, empty, Map.of(), false).value()).isEqualTo("[]");
	}

	/**
	 * 拒绝外部伪造聚合、重复键、列错位、类型不匹配和追加后的超限集合。
	 */
	@Test
	void rejectsForgedOrMisalignedAggregations() {
		LogicArgumentDTO repeated = new LogicArgumentDTO("STRING_LIST", "[\"x\",\"x\"]");
		LogicArgumentDTO numbers = new LogicArgumentDTO("NUMBER_LIST", "[1,2]");
		LogicDefinitionDTO forged = new LogicDefinitionDTO("bad", "伪造", "",
				List.of(new LogicInputDTO("data", "AGGREGATION_2D", "")), List.of(block("out", "VALUE", ref("data"))),
				"AGGREGATION_2D", List.of());
		assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor, forged));
		assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor,
				definition("AGGREGATION_2D", block("a", "VALUE", new LogicArgumentDTO("AGGREGATION_2D", "[]")))));
		for (LogicDefinitionDTO invalid : List.of(
				definition("AGGREGATION_2D", block("a", "AGGREGATE_2D", repeated, numbers)),
				definition("AGGREGATION_3D", block("a", "AGGREGATE_3D", repeated, repeated, numbers)),
				definition("AGGREGATION_3D", block("a", "AGGREGATE_3D", repeated, numbers, numbers)),
				definition("AGGREGATION_2D",
						block("a", "AGGREGATE_2D", new LogicArgumentDTO("STRING_LIST", "[]"), numbers)))) {
			assertCode("LOGIC_INVALID", () -> this.engine.evaluate(this.actor, null, invalid, Map.of(), false));
		}
		LogicEngine constrained = new LogicEngine(new LogicProperties(2000, 16, 2, 1000, 1), this.reader);
		assertCode("LOGIC_LIMIT", () -> constrained.evaluate(this.actor, null,
				definition("NUMBER_LIST", block("a", "APPEND_NUMBER", numbers, number("3"))), Map.of(), false));
	}

	/**
	 * 断言错误定位到单个样例，后续样例继续执行并按声明类型比较。
	 */
	@Test
	void isolatesTestFailuresAndComparesCanonicalResults() {
		LogicDefinitionDTO definition = new LogicDefinitionDTO("ratio", "比例", "",
				List.of(new LogicInputDTO("x", "NUMBER", "")), List.of(block("ratio", "DIVIDE", number("1"), ref("x"))),
				"NUMBER",
				List.of(new LogicTestDTO("除零", Map.of("x", "0"), "0"), new LogicTestDTO("不匹配", Map.of("x", "1"), "2"),
						new LogicTestDTO("额外参数", Map.of("x", "1", "y", "1"), "1"),
						new LogicTestDTO("数值一致", Map.of("x", "2"), "0.500")));
		List<LogicAssertionDTO> assertions = this.engine.test(this.actor, definition);
		assertThat(assertions).extracting(LogicAssertionDTO::passed).containsExactly(false, false, false, true);
		assertThat(assertions.getFirst().message()).contains("除数不能为零");
		assertThat(assertions).extracting(LogicAssertionDTO::actual).containsExactly("", "1", "", "0.5");
	}

	/**
	 * 静态校验拒绝未知运算、前向引用、自引用、重名、类型与签名错误。
	 */
	@Test
	void rejectsUnsafeOrInconsistentDefinitionsBeforeCalculation() {
		List<LogicDefinitionDTO> invalid = List.of(definition("NUMBER", block("a", "EVAL", number("1"))),
				definition("NUMBER", block("a", "VALUE", ref("b")), block("b", "VALUE", number("1"))),
				definition("NUMBER", block("a", "VALUE", ref("a"))),
				definition("NUMBER", block("a", "VALUE", number("1")), block("a", "VALUE", number("2"))),
				definition("NUMBER", block("a", "ADD", number("1"))),
				definition("NUMBER", block("a", "VALUE", new LogicArgumentDTO("DATE", "2023-02-29"))),
				definition("NUMBER",
						block("a", "IF", new LogicArgumentDTO("BOOLEAN", "true"), number("1"),
								new LogicArgumentDTO("STRING", "2"))),
				definition("DATE", block("a", "VALUE", number("1"))));
		for (LogicDefinitionDTO definition : invalid) {
			assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor, definition));
		}
	}

	/**
	 * 禁止嵌套集合、指数放大、越界数值、非法 JSON 和字符串内容泄漏。
	 */
	@Test
	void rejectsUnboundedOrMalformedNumbersAndArrays() {
		for (String invalid : List.of("[[1]]", "[1] [2]", "[true]", "[null]", "[1e100000000]", "[\"sensitive-data\"]",
				"[1,", "{}")) {
			LogicDefinitionDTO definition = definition("NUMBER_LIST",
					block("x", "VALUE", new LogicArgumentDTO("NUMBER_LIST", invalid)));
			BusinessException error = assertThrows(BusinessException.class,
					() -> this.engine.evaluate(this.actor, null, definition, Map.of(), false));
			assertThat(error.code()).isEqualTo("LOGIC_INVALID");
			assertThat(error.getMessage()).doesNotContain("sensitive-data");
		}
		assertCode("LOGIC_CALCULATION", () -> this.engine.evaluate(this.actor, null,
				definition("NUMBER", block("x", "MULTIPLY", number("9".repeat(38)), number("2"))), Map.of(), false));
		assertCode("LOGIC_CALCULATION",
				() -> this.engine.evaluate(this.actor, null,
						definition("NUMBER", block("x", "AVERAGE", new LogicArgumentDTO("NUMBER_LIST", "[]"))),
						Map.of(), false));
	}

	/**
	 * 计算深度取最长依赖路径；并发许可在异常后释放，整组断言共用累计字符限额。
	 */
	@Test
	void limitsWorkAcrossStepsAndTestCases() {
		LogicEngine constrained = new LogicEngine(new LogicProperties(2000, 1, 2, 8, 1), this.reader);
		assertCode("LOGIC_DEPTH", () -> constrained.validate(this.actor,
				definition("NUMBER", block("a", "VALUE", number("1")), block("b", "VALUE", ref("a")))));
		assertCode("LOGIC_LIMIT", () -> constrained.validate(this.actor,
				definition("NUMBER_LIST", block("a", "VALUE", new LogicArgumentDTO("NUMBER_LIST", "[1,2,3]")))));
		LogicDefinitionDTO batch = new LogicDefinitionDTO("test", "测试", "", List.of(),
				List.of(block("x", "VALUE", number("12"))), "NUMBER",
				List.of(new LogicTestDTO("一", Map.of(), "12"), new LogicTestDTO("二", Map.of(), "12")));
		assertCode("LOGIC_LIMIT", () -> constrained.test(this.actor, batch));
		assertThat(constrained
			.evaluate(this.actor, null,
					definition("NUMBER", block("a", "VALUE", number("1")), block("b", "VALUE", number("2"))), Map.of(),
					false)
			.value()).isEqualTo("2");
	}

	/**
	 * 试算以输入值为搜索词，计数结果可继续参与算术运算。
	 */
	@Test
	void countsMatchingObjectsBeforeOtherCalculations() {
		var definition = objectFunction("NUMBER", block("count", "SET_COUNT", ref("orders")),
				block("doubleCount", "MULTIPLY", ref("count"), number("2")));
		var query = new ObjectQueryDTO("待处理", List.of(), "", false, 1, 1);
		when(this.reader.countQuery(this.actor, "order", query)).thenReturn(1024L);
		assertThat(this.engine.evaluate(this.actor, null, definition, Map.of("orders", "待处理"), true).value())
			.isEqualTo("2048");
		assertCode("LOGIC_INVALID",
				() -> this.engine.evaluate(this.actor, null, definition, Map.of("orders", "a".repeat(129)), false));
	}

	/**
	 * 绑定的类型必须一致，普通参数及调用方传入的文本不能代替集合。
	 */
	@Test
	void rejectsForgedSetBindings() {
		var definition = objectFunction("NUMBER", block("count", "SET_COUNT", ref("orders")));
		for (var types : List.of(Map.of("orders", "other"), Map.<String, String>of()))
			assertCode("LOGIC_INVALID",
					() -> this.engine.validateInputs(this.actor, definition, Set.of("orders"), Map.of(), types));
		assertCode("LOGIC_INVALID",
				() -> this.engine.evaluate(this.actor, Map.of(), definition, Map.of("orders", ""), false));
		assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor,
				objectFunction("NUMBER", block("count", "SET_COUNT", number("1")))));
		assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor, objectFunction("AGGREGATION_2D",
				block("groups", "SET_AGGREGATE_2D", ref("orders"), ref("orders"), text("COUNT"), text("")))));
		assertCode("LOGIC_INVALID", () -> this.engine.validate(this.actor,
				objectFunction("NUMBER", block("copy", "VALUE", ref("orders")))));
		verifyNoInteractions(this.reader);
	}

	/**
	 * 传递完整的集合查询，授权结果只包含分组键和非空的精确数值。
	 */
	@Test
	void aggregatesBoundExpressionWithoutFetchingRows() {
		var definition = objectFunction("AGGREGATION_3D", block("buckets", "SET_AGGREGATE_3D", ref("orders"),
				text("day"), text("region"), text("SUM"), text("amount")));
		var fields = List.of("day", "region");
		this.engine.validateInputs(this.actor, definition, Set.of("orders"), Map.of(), Map.of("orders", "order"));
		verify(this.reader).validateAggregation(this.actor, "order", fields, ObjectAggregateOperator.SUM, "amount");
		var step = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "待处理", List.of(), List.of("row"));
		var query = new ObjectQueryDTO("已确认", List.of(), "", false, 3, 5, List.of(step), "");
		var result = List.of(new ObjectBucketDTO(List.of("12", "east"), "9007199254740993.123", 10),
				new ObjectBucketDTO(List.of("12", "west"), "", 5));
		when(this.reader.aggregate(this.actor, "order", query, fields, ObjectAggregateOperator.SUM, "amount"))
			.thenReturn(result);
		assertThat(this.engine.evaluate(this.actor, Map.of("orders", query), definition, Map.of(), false).value())
			.isEqualTo("[{\"keys\":[\"12\",\"east\"],\"value\":\"9007199254740993.123\"}]");
		var constrained = new LogicEngine(new LogicProperties(2000, 16, 1, 1000, 1), this.reader);
		assertCode("LOGIC_LIMIT",
				() -> constrained.evaluate(this.actor, Map.of("orders", query), definition, Map.of(), false));
	}

	/**
	 * 一次授权贯穿函数和对象读取，撤销实例权限后下一次调用被拒绝。
	 */
	@Test
	void requiresCurrentObjectPermissionsWhenCallingFunctions() {
		var provider = mock(AuthorizationDataProvider.class);
		var access = new LogicExecutionAccess(mock(RoleAdmissionLookup.class), provider,
				mock(AuthorizationService.class));
		var definition = objectFunction("NUMBER", block("count", "SET_COUNT", ref("orders")));
		var allowed = new EffectiveAuthorizationDTO(this.actor, Set.of(),
				Set.of("logic:function:read", "logic:function:execute", "object:type:read", "object:instance:read"),
				Map.of(), Map.of());
		var revoked = new EffectiveAuthorizationDTO(this.actor, Set.of(),
				Set.of("logic:function:read", "logic:function:execute", "object:type:read"), Map.of(), Map.of());
		when(provider.loadAuthorization(this.actor)).thenReturn(allowed, revoked);
		assertThat(access.policy(access.grant(this.actor), definition)).startsWith("owner-v1-");
		verify(provider).loadAuthorization(this.actor);
		assertCode("LOGIC_EXECUTION_DENIED", () -> access.policy(access.grant(this.actor), definition));
	}

	/**
	 * @param output 预期返回类型
	 * @param blocks 计算步骤
	 * @return 订单对象集合函数
	 */
	private static LogicDefinitionDTO objectFunction(String output, LogicBlockDTO... blocks) {
		return new LogicDefinitionDTO("orders", "统计", "",
				List.of(new LogicInputDTO("orders", "OBJECT_SET", "", "order")), List.of(blocks), output, List.of());
	}

	/**
	 * @param value 属性编码或运算符
	 * @return 固定文本参数
	 */
	private static LogicArgumentDTO text(String value) {
		return new LogicArgumentDTO("STRING", value);
	}

	/**
	 * 模拟精确抵达截止时间，验证集合迭代不会忽略超时。
	 */
	@Test
	void checksDeadlineInsideCollectionOperations() {
		AtomicLong clock = new AtomicLong();
		LogicBudget budget = new LogicBudget(new LogicProperties(1, 1, 1, 100, 1), clock::get);
		clock.set(999999);
		budget.checkTime();
		clock.incrementAndGet();
		assertCode("LOGIC_TIMEOUT", () -> budget.checkItems(1));
	}

	/**
	 * @param code 预期错误码
	 * @param operation 需要拒绝的操作
	 */
	private static void assertCode(String code, Runnable operation) {
		assertThat(assertThrows(BusinessException.class, operation::run).code()).isEqualTo(code);
	}

	/**
	 * @param output 函数返回类型
	 * @param blocks 依次计算的步骤
	 * @return 无输入、无样例的定义
	 */
	private static LogicDefinitionDTO definition(String output, LogicBlockDTO... blocks) {
		return new LogicDefinitionDTO("demo", "测试", "", List.of(), List.of(blocks), output, List.of());
	}

	/**
	 * @param name 结果名称
	 * @param op 内置运算
	 * @param args 运算参数
	 * @return 用于测试的计算块
	 */
	private static LogicBlockDTO block(String name, String op, LogicArgumentDTO... args) {
		return new LogicBlockDTO(name, op, List.of(args));
	}

	/**
	 * @param name 引用名
	 * @return 变量引用
	 */
	private static LogicArgumentDTO ref(String name) {
		return new LogicArgumentDTO("REF", name);
	}

	/**
	 * @param value 十进制文本
	 * @return 数值常量
	 */
	private static LogicArgumentDTO number(String value) {
		return new LogicArgumentDTO("NUMBER", value);
	}

}
