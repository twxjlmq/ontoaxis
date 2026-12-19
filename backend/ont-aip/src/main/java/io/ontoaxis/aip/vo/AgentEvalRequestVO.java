package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/**
 * 运行评估集
 *
 * @param version 评估集版本
 * @param release 评估目标发布版
 * @param confirmed 已确认外发范围
 * @param pricePerCall 按模型调用估算的单价
 * @param caseNumber 单条用例序号，零表示全部
 * @param iterations 每条执行次数，默认一，最多三次
 * @param graderConfirmed 另行确认向模型裁判提交实际值和预期值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "运行评估集")
public record AgentEvalRequestVO(
		@Schema(description = "评估集版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version,
		@Schema(description = "评估目标发布版", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long release,
		@Schema(description = "已确认外发范围", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean confirmed,
		@Schema(description = "按模型调用估算的单价",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero @Digits(integer = 6,
						fraction = 6) BigDecimal pricePerCall,
		@Schema(description = "单条用例序号，零表示全部") Integer caseNumber,
		@Schema(description = "每条执行次数，默认一，最多三次") Integer iterations,
		@Schema(description = "已单独确认向模型裁判外发") Boolean graderConfirmed) {

}
