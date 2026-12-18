package io.ontoaxis.logic.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.logic.dto.LogicAssertionDTO;

/**
 * 函数测试结论。
 *
 * @param name 用例名
 * @param passed 是否通过
 * @param actual 实际值
 * @param message 校验结论
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数测试结论")
public record LogicAssertionVO(@Schema(description = "用例名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "是否通过", requiredMode = Schema.RequiredMode.REQUIRED) boolean passed,
		@Schema(description = "实际值", requiredMode = Schema.RequiredMode.REQUIRED) String actual,
		@Schema(description = "校验结论", requiredMode = Schema.RequiredMode.REQUIRED) String message) {
	/**
	 * @param item 执行服务返回的结果
	 * @return 对外响应
	 */
	public static LogicAssertionVO from(LogicAssertionDTO item) {
		return new LogicAssertionVO(item.name(), item.passed(), item.actual(), item.message());
	}
}
