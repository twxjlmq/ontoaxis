package io.ontoaxis.logic.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.logic.dto.LogicResultDTO;

/**
 * 函数执行结果。
 *
 * @param run 运行摘要
 * @param value 输出值或空串
 * @param steps 试算步骤
 * @param assertions 测试断言
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数执行结果")
public record LogicResultVO(@Schema(description = "运行摘要", requiredMode = Schema.RequiredMode.REQUIRED) LogicRunVO run,
		@Schema(description = "输出值或空串", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "试算步骤", requiredMode = Schema.RequiredMode.REQUIRED) List<LogicStepVO> steps,
		@Schema(description = "测试断言", requiredMode = Schema.RequiredMode.REQUIRED) List<LogicAssertionVO> assertions) {
	/**
	 * @param result 服务端执行结果
	 * @return 本次调用可见的返回值
	 */
	public static LogicResultVO from(LogicResultDTO result) {
		return new LogicResultVO(LogicRunVO.from(result.run()), result.value(),
				result.steps().stream().map(LogicStepVO::from).toList(),
				result.assertions().stream().map(LogicAssertionVO::from).toList());
	}
}
