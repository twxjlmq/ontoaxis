package io.ontoaxis.logic.service.impl;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.logic.config.LogicProperties;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicAssertionDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicStepDTO;
import io.ontoaxis.logic.dto.LogicTestDTO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 函数计算语义、断言隔离及资源约束。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LogicEngineTest {

	private final LogicEngine engine = new LogicEngine(new LogicProperties(2000, 16, 1000, 100000, 1));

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
		LogicEvaluationDTO preview = this.engine.evaluate(definition,
				Map.of("due", "2024-02-28", "actual", "2024-03-03"), true);
		assertThat(preview.steps()).extracting(LogicStepDTO::value).containsExactly("2024-02-29", "3", "true", "高");
		assertThat(preview.steps()).extracting(LogicStepDTO::type)
			.containsExactly("DATE", "NUMBER", "BOOLEAN", "STRING");
		assertThat(preview.value()).isEqualTo("高");
		LogicEvaluationDTO run = this.engine.evaluate(definition, Map.of("due", "2024-02-28", "actual", "2024-03-02"),
				false);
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
		LogicEvaluationDTO result = this.engine.evaluate(definition, Map.of(), true);
		assertThat(result.steps()).extracting(LogicStepDTO::value)
			.containsExactly("[0.2,0.1,0.2]", "0.5", "3", "0.166666666666666667", "0.17");
		LogicDefinitionDTO exact = definition("NUMBER",
				block("x", "SUM", new LogicArgumentDTO("NUMBER_LIST", "[9007199254740993,0.2]")));
		assertThat(this.engine.evaluate(exact, Map.of(), false).value()).isEqualTo("9007199254740993.2");
		LogicDefinitionDTO filtered = definition("STRING_LIST", block("x", "FILTER_EQ",
				new LogicArgumentDTO("STRING_LIST", "[\"a\",\"b\",\"a\"]"), new LogicArgumentDTO("STRING", "a")));
		assertThat(this.engine.evaluate(filtered, Map.of(), false).value()).isEqualTo("[\"a\",\"a\"]");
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
		List<LogicAssertionDTO> assertions = this.engine.test(definition);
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
			assertCode("LOGIC_INVALID", () -> this.engine.validate(definition));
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
					() -> this.engine.evaluate(definition, Map.of(), false));
			assertThat(error.code()).isEqualTo("LOGIC_INVALID");
			assertThat(error.getMessage()).doesNotContain("sensitive-data");
		}
		assertCode("LOGIC_CALCULATION",
				() -> this.engine.evaluate(
						definition("NUMBER", block("x", "MULTIPLY", number("9".repeat(38)), number("2"))), Map.of(),
						false));
		assertCode("LOGIC_CALCULATION",
				() -> this.engine.evaluate(
						definition("NUMBER", block("x", "AVERAGE", new LogicArgumentDTO("NUMBER_LIST", "[]"))),
						Map.of(), false));
	}

	/**
	 * 计算深度取最长依赖路径；并发许可在异常后释放，整组断言共用累计字符限额。
	 */
	@Test
	void limitsWorkAcrossStepsAndTestCases() {
		LogicEngine constrained = new LogicEngine(new LogicProperties(2000, 1, 2, 8, 1));
		assertCode("LOGIC_DEPTH", () -> constrained
			.validate(definition("NUMBER", block("a", "VALUE", number("1")), block("b", "VALUE", ref("a")))));
		assertCode("LOGIC_LIMIT", () -> constrained
			.validate(definition("NUMBER_LIST", block("a", "VALUE", new LogicArgumentDTO("NUMBER_LIST", "[1,2,3]")))));
		LogicDefinitionDTO batch = new LogicDefinitionDTO("test", "测试", "", List.of(),
				List.of(block("x", "VALUE", number("12"))), "NUMBER",
				List.of(new LogicTestDTO("一", Map.of(), "12"), new LogicTestDTO("二", Map.of(), "12")));
		assertCode("LOGIC_LIMIT", () -> constrained.test(batch));
		assertThat(constrained
			.evaluate(definition("NUMBER", block("a", "VALUE", number("1")), block("b", "VALUE", number("2"))),
					Map.of(), false)
			.value()).isEqualTo("2");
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
