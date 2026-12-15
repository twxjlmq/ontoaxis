package io.ontoaxis.basic.repository.impl;

import java.util.Map;
import java.util.Optional;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.DictionaryRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 在同一事务内保存字典和子项，并发布审计事件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class DictionaryStore {

	private final Optional<DictionaryRepository> dictionaryRepository;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * @param dictionaryRepository 字典仓储，无数据源时为空
	 * @param applicationEventPublisher 审计事件发布器
	 */
	public DictionaryStore(Optional<DictionaryRepository> dictionaryRepository,
			ApplicationEventPublisher applicationEventPublisher) {
		this.dictionaryRepository = dictionaryRepository;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	/**
	 * @return 缺少业务数据源时返回的安全错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "DICTIONARY_UNAVAILABLE", "请配置业务数据库");
	}

	/**
	 * @return 当前字典仓储
	 */
	private DictionaryRepository repository() {
		return this.dictionaryRepository.orElseThrow(this::unavailable);
	}

	/**
	 * @param query 名称或编码片段
	 * @param page 从一开始的页码
	 * @param pageSize 每页条数
	 * @return 按顺序和编码稳定排序的定义
	 */
	public AccessPage<DictionaryDTO> findDictionaries(String query, int page, int pageSize) {
		Page<SysDictionary> rows = repository().findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(query, query,
				PageRequest.of(page - 1, pageSize, Sort.by("sortOrder", "code")));
		return new AccessPage<>(rows.map(this::snapshot).getContent(), rows.getTotalElements());
	}

	/**
	 * @param code 稳定编码
	 * @return 是否已占用
	 */
	public boolean existsCode(String code) {
		return repository().existsByCode(code);
	}

	/**
	 * @param id 字典标识
	 * @return 必须存在的字典
	 */
	public SysDictionary getDictionary(String id) {
		return repository().findById(UuidIdentifier.normalize(id))
			.orElseThrow(() -> new BusinessException(404, "DICTIONARY_NOT_FOUND", "字典不存在"));
	}

	/**
	 * @param row 当前字典
	 * @return 变更前后可独立使用的快照
	 */
	public DictionaryDTO snapshot(SysDictionary row) {
		return new DictionaryDTO(row.getId(), row.getCode(), row.getName(), row.getEnabled(), row.getSortOrder(),
				row.getItems(), row.getVersion());
	}

	/**
	 * @param row 已完成业务校验的字典
	 * @param before 修改前快照，创建时为空
	 * @param metadata 可信操作人
	 * @return 已刷新乐观版本的快照
	 */
	public DictionaryDTO save(SysDictionary row, DictionaryDTO before, WriteMetadataDTO metadata) {
		// 仅修改子项时也更新父记录，统一校验整棵树的乐观锁。
		if (before != null)
			row.setUpdateTime(java.time.LocalDateTime.now());
		metadata.applyRecordActor(row, before == null);
		DictionaryDTO after = snapshot(repository().saveAndFlush(row));
		publishChangeAudit(before, after, before == null ? "CREATE" : "UPDATE", metadata);
		return after;
	}

	/**
	 * @param row 已核验目标字典
	 * @param metadata 可信操作人
	 */
	public void delete(SysDictionary row, WriteMetadataDTO metadata) {
		repository().delete(row);
		publishChangeAudit(snapshot(row), null, "DELETE", metadata);
	}

	/**
	 * @param before 旧定义，创建时为空
	 * @param after 新定义，删除时为空
	 * @param operation 变更类型
	 * @param metadata 可信操作人
	 */
	private void publishChangeAudit(DictionaryDTO before, DictionaryDTO after, String operation,
			WriteMetadataDTO metadata) {
		DictionaryDTO target = after == null ? before : after;
		SystemAuditEvents.publish(this.applicationEventPublisher, SysDictionary.class, before, after,
				new DataChangeMetadataDTO("DICTIONARY", target.id(), operation, metadata.actor(), null,
						(long) target.version(), Map.of()));
	}

}
