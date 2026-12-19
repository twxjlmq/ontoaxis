package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * 关联同步与匹配报告。
 *
 * @param id 运行标识
 * @param typeId 关联类型标识
 * @param release 关联版本
 * @param status 运行状态
 * @param preview 仅比较差异
 * @param retryOf 关联的原失败运行号，首次运行为空串
 * @param matched 有效匹配数
 * @param created 新建数量
 * @param ended 终止数量
 * @param issues 断链及质量诊断
 * @param startedAt 启动时间
 * @param finishedAt 结束时间，可空
 * @param cursorField 递增列名，全量时为空串
 * @param cursorValue 当前运行已提交的游标，无提交时为空串
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "关联同步与匹配报告")
public record LinkSyncRunVO(@Schema(description = "运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "关联类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "关联版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "运行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "仅比较差异", requiredMode = Schema.RequiredMode.REQUIRED) boolean preview,
		@Schema(description = "原失败运行号，首次运行为空串", requiredMode = Schema.RequiredMode.REQUIRED) String retryOf,
		@Schema(description = "有效匹配数", requiredMode = Schema.RequiredMode.REQUIRED) int matched,
		@Schema(description = "新建数量", requiredMode = Schema.RequiredMode.REQUIRED) int created,
		@Schema(description = "终止数量", requiredMode = Schema.RequiredMode.REQUIRED) int ended,
		@Schema(description = "断链及质量诊断", requiredMode = Schema.RequiredMode.REQUIRED) List<String> issues,
		@Schema(description = "启动时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "结束时间，可空", nullable = true) Instant finishedAt,
		@Schema(description = "递增列名，全量时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String cursorField,
		@Schema(description = "本次已提交的游标，预览、失败或全量时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String cursorValue,
		@Schema(description = "记录审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * 将业务结果转换为接口视图。
	 * @param value 关联服务返回值
	 * @return 对外视图
	 */
	public static LinkSyncRunVO from(LinkSyncRunDTO value) {
		return new LinkSyncRunVO(value.id(), value.typeId(), value.release(), value.status(), value.preview(),
				value.retryOf(), value.matched(), value.created(), value.ended(), value.issues(), value.startedAt(),
				value.finishedAt(), value.cursorField(), value.cursorValue(), value.audit());
	}
}
