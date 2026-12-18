package io.ontoaxis.dataconnection.repository;

import io.ontoaxis.dataconnection.entity.OntOnlineDocumentRecord;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * 按已授权来源分页查询同步记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OnlineDocumentRecordRepository extends Repository<OntOnlineDocumentRecord, String> {

	/**
	 * 新记录按完成时间倒序，同一时间按标识稳定分页。
	 * @param sourceId 目标来源
	 * @param page 页码与大小
	 * @return 同步记录
	 */
	Page<OntOnlineDocumentRecord> findBySourceIdOrderBySyncedAtDescIdDesc(String sourceId, Pageable page);

	/**
	 * 追加同步记录。
	 * @param record 同步事实
	 * @return 已存记录
	 */
	OntOnlineDocumentRecord save(OntOnlineDocumentRecord record);

	/** 成功同步后先生成创建时间再返回审计摘要。 */
	OntOnlineDocumentRecord saveAndFlush(OntOnlineDocumentRecord record);

}
