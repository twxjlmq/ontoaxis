package io.ontoaxis.object.vo;

import java.time.Instant;
import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 固定类型与数据集版本的一次对象同步或差异预览。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象同步运行与差异汇总")
public record ObjectSyncRunVO(@Schema(description = "同步运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "分配给数据集读取的标识", requiredMode = Schema.RequiredMode.REQUIRED) String readId,
		@Schema(description = "对象类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "对象类型与映射发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "逻辑数据集标识", requiredMode = Schema.RequiredMode.REQUIRED) String datasetId,
		@Schema(description = "数据集版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "仅试算，不改变对象", requiredMode = Schema.RequiredMode.REQUIRED) boolean preview,
		@Schema(description = "原失败或取消运行标识，首次为空串", requiredMode = Schema.RequiredMode.REQUIRED) String retryOf,
		@Schema(description = "运行状态", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"RUNNING", "SUCCEEDED", "FAILED", "CANCELLED" }) String status,
		@Schema(description = "开始读取时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "运行结束时间", nullable = true) Instant finishedAt,
		@Schema(description = "新增对象数", requiredMode = Schema.RequiredMode.REQUIRED) int created,
		@Schema(description = "变化或恢复对象数", requiredMode = Schema.RequiredMode.REQUIRED) int updated,
		@Schema(description = "未改变的来源对象数", requiredMode = Schema.RequiredMode.REQUIRED) int unchanged,
		@Schema(description = "新标记为待删除的对象数", requiredMode = Schema.RequiredMode.REQUIRED) int missing,
		@Schema(description = "增量同步列，全量为空串", requiredMode = Schema.RequiredMode.REQUIRED) String cursorField,
		@Schema(description = "正式提交的增量边界，无进度时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String cursorValue,
		@Schema(description = "质量问题或失败原因，最多二十条", requiredMode = Schema.RequiredMode.REQUIRED) List<String> issues,
		@Schema(description = "运行审计信息", nullable = true) RecordAuditDTO audit){

	/**
	 * 仅返回运行摘要，不返回源行内容。
	 * @param value 同步运行结果
	 * @return 面向调用方的运行摘要
	 */
	public static ObjectSyncRunVO from(ObjectSyncRunDTO value) {
		return new ObjectSyncRunVO(value.id(), value.readId(), value.typeId(), value.release(), value.datasetId(),
				value.revision(), value.preview(), value.retryOf(), value.status(), value.startedAt(),
				value.finishedAt(), value.created(), value.updated(), value.unchanged(), value.missing(),
				value.cursorField(), value.cursorValue(), value.issues(), value.audit());
	}

}
