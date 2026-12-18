package io.ontoaxis.basic.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "任务提交请求")
public record TaskSubmissionVO(@NotBlank @Size(max = 50) @Schema(description = "请求幂等键 UUID") String requestKey) {
}
