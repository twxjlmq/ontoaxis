package io.ontoaxis.basic.repository;

import java.util.Optional;

import io.ontoaxis.basic.entity.SysDictionaryRelease;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 按来源字典和版本读取已发布的不可变快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DictionaryReleaseRepository extends BaseRepository<SysDictionaryRelease> {

	/**
	 * @param dictionaryId 来源字典
	 * @param revision 发布时的字典版本
	 * @return 对应版本的历史快照
	 */
	Optional<SysDictionaryRelease> findByDictionaryIdAndRevision(String dictionaryId, int revision);

	/**
	 * @param dictionaryId 来源字典
	 * @param page 有界分页
	 * @return 从新到旧的已发布快照
	 */
	Page<SysDictionaryRelease> findByDictionaryIdOrderByRevisionDesc(String dictionaryId, Pageable page);

}
