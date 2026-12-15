package io.ontoaxis.basic.repository.impl;

import java.util.Map;
import java.util.Optional;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.entity.SysDictionaryRelease;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.DictionaryReleaseRepository;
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
 * 将字典与选项作为一个版本写入，独立保留计算快照和提交后的管理审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class DictionaryStore {

	private final Optional<DictionaryRepository> dictionaryRepository;

	private final Optional<DictionaryReleaseRepository> dictionaryReleaseRepository;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * @param dictionaryRepository 字典仓储，无数据源时为空
	 * @param dictionaryReleaseRepository 历史仓储，无数据源时为空
	 * @param applicationEventPublisher 审计事件发布器
	 */
	public DictionaryStore(Optional<DictionaryRepository> dictionaryRepository,
			Optional<DictionaryReleaseRepository> dictionaryReleaseRepository,
			ApplicationEventPublisher applicationEventPublisher) {
		this.dictionaryRepository = dictionaryRepository;
		this.dictionaryReleaseRepository = dictionaryReleaseRepository;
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
				row.getItems(), row.getPublishedVersion(), row.getVersion());
	}

	/**
	 * @param row 已完成业务校验的字典
	 * @param before 修改前快照，创建时为空
	 * @param metadata 可信操作人
	 * @return 已刷新乐观版本的快照
	 */
	public DictionaryDTO save(SysDictionary row, DictionaryDTO before, WriteMetadataDTO metadata) {
		metadata.applyRecordActor(row, before == null);
		DictionaryDTO after = snapshot(repository().saveAndFlush(row));
		publishChangeAudit(before, after, before == null ? "CREATE" : "UPDATE", metadata);
		return after;
	}

	/**
	 * @param row 版本已核对的当前字典
	 * @param metadata 可信操作人
	 * @return 与发布指针同事务持久化的快照
	 */
	public DictionaryDTO publish(SysDictionary row, WriteMetadataDTO metadata) {
		DictionaryDTO before = snapshot(row);
		row.setPublishedVersion(Math.incrementExact(before.version()));
		metadata.applyRecordActor(row, false);
		DictionaryDTO after = snapshot(repository().saveAndFlush(row));
		SysDictionaryRelease release = new SysDictionaryRelease();
		release.setDictionaryId(after.id());
		release.setRevision(after.version());
		release.setSnapshot(after);
		metadata.applyRecordActor(release, true);
		this.dictionaryReleaseRepository.orElseThrow(this::unavailable).saveAndFlush(release);
		publishChangeAudit(before, after, "PUBLISH", metadata);
		return after;
	}

	/**
	 * @param id 来源字典
	 * @param version 固定的计算版本
	 * @return 必须存在的快照
	 */
	public DictionaryDTO getRelease(String id, int version) {
		return this.dictionaryReleaseRepository.orElseThrow(this::unavailable)
			.findByDictionaryIdAndRevision(UuidIdentifier.normalize(id), version)
			.orElseThrow(() -> new BusinessException(404, "RELEASE_NOT_FOUND", "字典发布版本不存在"))
			.getSnapshot();
	}

	/**
	 * @param id 来源字典
	 * @param page 页码
	 * @param pageSize 每页条数
	 * @return 由新到旧的发布记录
	 */
	public AccessPage<DictionaryDTO> findReleases(String id, int page, int pageSize) {
		Page<SysDictionaryRelease> releases = this.dictionaryReleaseRepository.orElseThrow(this::unavailable)
			.findByDictionaryIdOrderByRevisionDesc(UuidIdentifier.normalize(id), PageRequest.of(page - 1, pageSize));
		return new AccessPage<>(releases.map(SysDictionaryRelease::getSnapshot).getContent(),
				releases.getTotalElements());
	}

	/**
	 * @param row 已核验无发布引用的字典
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
