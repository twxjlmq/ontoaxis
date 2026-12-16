package io.ontoaxis.basic.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.repository.impl.DictionaryStore;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维护字典及多层选项，保存后立即生效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultDictionaryService implements DictionaryService {

	private static final int MAX_TREE_ROWS = 10000;

	private final DictionaryStore dictionaryStore;

	/**
	 * @param dictionaryStore 节点存储
	 */
	public DefaultDictionaryService(DictionaryStore dictionaryStore) {
		this.dictionaryStore = dictionaryStore;
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<DictionaryDTO> findDictionaries(String parentId, String query, int page, int pageSize) {
		PageRequest.validateSearch(query, page, pageSize);
		return this.dictionaryStore.page(parentId == null ? null : UuidIdentifier.normalize(parentId), query.strip(),
				page, pageSize, false);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<DictionaryDTO> findChildren(String code, String parentId, int page, int pageSize) {
		PageRequest.validateSearch("", page, pageSize);
		if ((code == null) == (parentId == null))
			throw invalid("请指定根字典编码或上级标识之一");
		String id = code == null ? UuidIdentifier.normalize(parentId) : this.dictionaryStore.root(code).getId();
		if (!selectable(id))
			return new AccessPage<>(List.of(), 0);
		return this.dictionaryStore.page(id, "", page, pageSize, true);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<DictionaryDTO> findTree(String code) {
		SysDictionary root = this.dictionaryStore.root(code);
		return root.getEnabled() ? descendants(root.getId()) : List.of();
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<DictionaryDTO> findOptions(String id) {
		String key = UuidIdentifier.normalize(id);
		return selectable(key) ? descendants(key) : List.of();
	}

	/**
	 * @param id 节点标识
	 * @return 当前节点及所有祖先是否启用
	 */
	private boolean selectable(String id) {
		return this.dictionaryStore.ancestors(id).stream().allMatch(SysDictionary::getEnabled);
	}

	/**
	 * @param id 启用的起点
	 * @return 有界的完整后代，保留同级顺序
	 */
	private List<DictionaryDTO> descendants(String id) {
		List<DictionaryDTO> rows = this.dictionaryStore.branch(id, MAX_TREE_ROWS + 1);
		if (rows.size() > MAX_TREE_ROWS)
			throw invalid("字典结果过大，请按上级分页查询");
		return rows.stream()
			.sorted(Comparator.comparingInt(DictionaryDTO::sortOrder).thenComparing(DictionaryDTO::code))
			.toList();
	}

	@Override
	@Transactional
	public DictionaryDTO create(DictionaryCommandDTO command, WriteMetadataDTO metadata) {
		validateDefinition(command);
		SysDictionary row = new SysDictionary();
		if (command.parentId() != null) {
			this.dictionaryStore.lockRoot(command.parentId());
			row.setParentId(this.dictionaryStore.getDictionary(command.parentId()).getId());
		}
		if (this.dictionaryStore.existsCode(row.getParentId(), command.code()))
			throw conflict("字典编码已存在");
		row.setCode(command.code());
		applyDefinition(row, command);
		return this.dictionaryStore.save(row, null, metadata);
	}

	@Override
	@Transactional
	public DictionaryDTO update(String id, DictionaryCommandDTO command, WriteMetadataDTO metadata) {
		validateDefinition(command);
		String root = this.dictionaryStore.lockRoot(id).getId();
		SysDictionary row = this.dictionaryStore.getDictionary(id);
		if (!row.getCode().equals(command.code()))
			throw invalid("字典编码不可修改");
		DictionaryDTO before = this.dictionaryStore.snapshot(row);
		String parentId = command.parentId() == null ? null : UuidIdentifier.normalize(command.parentId());
		if (!Objects.equals(row.getParentId(), parentId)) {
			if (row.getParentId() == null || parentId == null)
				throw invalid("不能改变根字典身份");
			List<SysDictionary> path = this.dictionaryStore.ancestors(parentId);
			if (path.stream().noneMatch(node -> root.equals(node.getId()))
					|| path.stream().anyMatch(node -> row.getId().equals(node.getId()))) {
				throw invalid("上级必须属于同一字典且不能形成循环");
			}
			if (this.dictionaryStore.existsCode(parentId, row.getCode()))
				throw conflict("目标上级下已存在相同编码");
			row.setParentId(parentId);
		}
		applyDefinition(row, command);
		if (before.equals(this.dictionaryStore.snapshot(row)))
			return before;
		return this.dictionaryStore.save(row, before, metadata);
	}

	@Override
	@Transactional
	public void delete(String id, WriteMetadataDTO metadata) {
		this.dictionaryStore.lockRoot(id);
		SysDictionary row = this.dictionaryStore.getDictionary(id);
		if (this.dictionaryStore.hasChildren(row.getId()))
			throw conflict("请先移动或删除下级节点");
		this.dictionaryStore.delete(row, metadata);
	}

	/**
	 * @param command 单个节点输入
	 */
	private void validateDefinition(DictionaryCommandDTO command) {
		if (command == null || command.code() == null
				|| !command.code()
					.matches(command.parentId() == null ? "[a-z][a-z0-9_-]{0,63}" : "[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}")
				|| command.name() == null || command.name().isBlank() || command.name().length() > 80
				|| command.sortOrder() < 0 || command.sortOrder() > 100000
				|| (command.remark() != null && command.remark().length() > 500)) {
			throw invalid("字典编码、名称、排序或备注不正确");
		}
	}

	/**
	 * @param row 字典节点
	 * @param command 已校验输入
	 */
	private void applyDefinition(SysDictionary row, DictionaryCommandDTO command) {
		row.setEnabled(command.enabled());
		row.setName(command.name().strip());
		row.setSortOrder(command.sortOrder());
		row.setRemark(command.remark() == null ? null : command.remark().strip());
	}

	/**
	 * @param message 输入错误
	 * @return 校验异常
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(400, "INVALID_DICTIONARY", message);
	}

	/**
	 * @param message 冲突原因
	 * @return 字典状态冲突
	 */
	private BusinessException conflict(String message) {
		return new BusinessException(409, "DICTIONARY_CONFLICT", message);
	}

}
