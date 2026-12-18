package io.ontoaxis.dataconnection.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 来源样例，最多二十行和五十列。
 *
 * @param columns 样例列名
 * @param rows 按列顺序排列的展示值
 * @param nullCounts 按列顺序统计的真实空值数量
 * @param keyCandidates 仅依据当前样例推测的单列键候选
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "来源样例，最多二十行和五十列")
public record SourceSampleVO(
		@Schema(description = "列名", requiredMode = Schema.RequiredMode.REQUIRED) List<String> columns,
		@Schema(description = "按列顺序排列的样例值，长值截断", requiredMode = Schema.RequiredMode.REQUIRED) List<List<String>> rows,
		@Schema(description = "按列顺序统计的样例空值数量，不含文本 NULL",
				requiredMode = Schema.RequiredMode.REQUIRED) List<Integer> nullCounts,
		@Schema(description = "样例中非空且唯一的单列键候选，非源库主键声明",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> keyCandidates) {

}
