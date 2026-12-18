package io.ontoaxis.core.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 返回记录实际保存的人员与时间。旧数据没有可靠来源时保持空值，展示回退由列表负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "记录创建与最近修改信息")
public record RecordAuditDTO(@Schema(description = "创建人标识", nullable = true) String creatorId,
		@Schema(description = "创建人", nullable = true) String creator,
		@Schema(description = "创建时间", nullable = true) Instant createTime,
		@Schema(description = "修改人标识", nullable = true) String updaterId,
		@Schema(description = "修改人", nullable = true) String updater,
		@Schema(description = "修改时间", nullable = true) Instant updateTime) {

	/** JPA 投影使用与实体同一时区，避免为读取审计信息额外加载正文。 */
	public RecordAuditDTO(String creatorId, String creator, LocalDateTime createTime, String updaterId, String updater,
			LocalDateTime updateTime) {
		this(creatorId, creator, instant(createTime), updaterId, updater, instant(updateTime));
	}

	/** 版本、运行等仅记录产生时的身份与时间。 */
	public RecordAuditDTO(String creatorId, String creator, LocalDateTime createTime) {
		this(creatorId, creator, instant(createTime), null, null, null);
	}

	/**
	 * @param row 已读取的 JPA 记录
	 * @return 记录保留的审计信息
	 */
	public static RecordAuditDTO from(AbstractRecordCreatorEntity row) {
		if (row instanceof AbstractRecordEntity mutable) {
			return new RecordAuditDTO(row.getCreatorId(), row.getCreator(), row.getCreateTime(), mutable.getUpdaterId(),
					mutable.getUpdater(), mutable.getUpdateTime());
		}
		return new RecordAuditDTO(row.getCreatorId(), row.getCreator(), row.getCreateTime());
	}

	private static Instant instant(LocalDateTime time) {
		return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
	}
}
