package io.ontoaxis.dataconnection.repository;

import io.ontoaxis.dataconnection.entity.OntSourceActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * 按来源与类别分页读取活动记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SourceActivityRepository extends Repository<OntSourceActivity, String> {

	OntSourceActivity save(OntSourceActivity activity);

	Page<OntSourceActivity> findBySourceIdAndCategoryOrderByOccurredAtDescIdDesc(String sourceId, String category,
			Pageable page);

}
