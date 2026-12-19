package io.ontoaxis.aip.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 评估器结果只接受目标声明的精确类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalGraderServiceTest {

	@Test
	void strictScoresAndBoolean() {
		assertThat(EvalGraderService.parse("true", true, true, null, "").passed()).isTrue();
		assertThat(EvalGraderService.parse("false", true, true, null, "").passed()).isFalse();
		assertThat(EvalGraderService.parse("0.8", false, true, 0.8, "MIN").passed()).isTrue();
		assertThat(EvalGraderService.parse("12", false, false, 10d, "MAX").passed()).isFalse();
		for (String invalid : java.util.List.of("null", "0.9 0.8", "true", "-0.01", "2", "NaN", "1e999", "[]", "{}",
				"\"0.9\"")) {
			assertThatThrownBy(() -> EvalGraderService.parse(invalid, false, true, 0.8, "MIN"))
				.isInstanceOf(BusinessException.class);
		}
	}

}
