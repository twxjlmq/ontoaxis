package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.DictionaryRepository;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 保存单个字典节点，并发布审计事件。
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
	 * @param parentId 上级，为空时查根节点
	 * @param query 搜索条件
	 * @param page 页码
	 * @param pageSize 页大小
	 * @param selectable 仅返回可选下级
	 * @return 同级节点
	 */
	public AccessPage<DictionaryDTO> page(String parentId, String query, int page, int pageSize, boolean selectable) {
		PageRequest request = PageRequest.of(page - 1, pageSize, Sort.by("sortOrder", "code"));
		Page<DictionaryDTO> rows = selectable
				? repository().findByParentIdAndEnabledTrue(parentId, request).map(this::snapshot)
				: repository().search(parentId, query, request);
		return new AccessPage<>(rows.getContent(), rows.getTotalElements());
	}

	/**
	 * @param parentId 直接上级，根节点为空
	 * @param code 稳定编码
	 * @return 是否已占用
	 */
	public boolean existsCode(String parentId, String code) {
		return repository().existsByParentIdAndCode(parentId, code);
	}

	/**
	 * @param id 节点标识
	 * @return 是否有下级
	 */
	public boolean hasChildren(String id) {
		return repository().existsByParentId(id);
	}

	/**
	 * @return 无对应节点时的错误
	 */
	private BusinessException missing() {
		return new BusinessException(404, "DICTIONARY_NOT_FOUND", "字典节点不存在");
	}

	/**
	 * @param code 根编码
	 * @return 字典根
	 */
	public SysDictionary root(String code) {
		return repository().findByParentIdIsNullAndCode(code).orElseThrow(this::missing);
	}

	/**
	 * @param id 任意节点标识
	 * @return 写事务内锁定的根
	 */
	public SysDictionary lockRoot(String id) {
		return repository().lockRoot(UuidIdentifier.normalize(id)).orElseThrow(this::missing);
	}

	/**
	 * @param id 节点标识
	 * @return 当前节点及所有祖先
	 */
	public List<SysDictionary> ancestors(String id) {
		List<SysDictionary> path = repository().ancestors(UuidIdentifier.normalize(id));
		if (path.isEmpty())
			throw missing();
		return path;
	}

	/**
	 * @param id 起点标识
	 * @param limit 最大读取量
	 * @return 可选择的后代
	 */
	public List<DictionaryDTO> branch(String id, int limit) {
		return repository().branch(id, limit).stream().map(this::snapshot).toList();
	}

	/**
	 * @param id 节点标识
	 * @return 必须存在的节点
	 */
	public SysDictionary getDictionary(String id) {
		return repository().findById(UuidIdentifier.normalize(id)).orElseThrow(this::missing);
	}

	/**
	 * @param parentId 上级节点
	 * @param codes 本次变更的编码
	 * @return 按编码索引的直接下级
	 */
	public Map<String, SysDictionary> children(String parentId, java.util.Set<String> codes) {
		return repository().findByParentIdAndCodeIn(parentId, codes)
			.stream()
			.collect(java.util.stream.Collectors.toMap(SysDictionary::getCode, row -> row));
	}

	/**
	 * @param row 当前字典
	 * @return 变更前后可独立使用的快照
	 */
	public DictionaryDTO snapshot(SysDictionary row) {
		return new DictionaryDTO(row.getId(), row.getCode(), row.getName(), row.getEnabled(), row.getSortOrder(),
				row.getParentId(), row.getRemark(), null, RecordAuditDTO.from(row));
	}

	/**
	 * @param row 已完成业务校验的字典
	 * @param before 修改前快照，创建时为空
	 * @param metadata 可信操作人
	 * @return 保存后的快照
	 */
	public DictionaryDTO save(SysDictionary row, DictionaryDTO before, WriteMetadataDTO metadata) {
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
				new DataChangeMetadataDTO("DICTIONARY", target.id(), operation, metadata.actor(), null, null,
						Map.of()));
	}

}
