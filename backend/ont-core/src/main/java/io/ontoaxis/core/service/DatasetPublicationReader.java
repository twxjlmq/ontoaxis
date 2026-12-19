package io.ontoaxis.core.service;

import java.util.List;

import io.ontoaxis.core.dto.DatasetQualityEventDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 按可见数据集读取已提交的连续发布修订号。回切及编辑元数据不会创建修订。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DatasetPublicationReader {

	/**
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @return 最新已发布修订号
	 */
	long latest(AuthenticatedIdentity actor, String id);

	/**
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @return 当前清单最新质量异常位置，无异常时为零
	 */
	default long qualityHead(AuthenticatedIdentity actor, String id) {
		throw new BusinessException(503, "DATASET_QUALITY_UNAVAILABLE", "质量检查暂不可用");
	}

	/**
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @param position 当前清单的质量异常位置
	 * @return 当前身份仍可访问的质量异常
	 */
	default DatasetQualityEventDTO qualityEvent(AuthenticatedIdentity actor, String id, long position) {
		if (position > 0) {
			var events = qualityEvents(actor, id, position - 1, position, 1);
			if (events.size() == 1 && events.getFirst().position() == position)
				return events.getFirst();
		}
		throw new BusinessException(404, "DATASET_QUALITY_MISSING", "质量事件不可访问");
	}

	/**
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @param after 上次已确认的位置
	 * @param through 本次扫描的最大位置
	 * @param limit 批次上限
	 * @return 按位置升序排列的异常
	 */
	default List<DatasetQualityEventDTO> qualityEvents(AuthenticatedIdentity actor, String id, long after, long through,
			int limit) {
		throw new BusinessException(503, "DATASET_QUALITY_UNAVAILABLE", "质量检查暂不可用");
	}

}
