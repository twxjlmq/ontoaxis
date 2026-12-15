package io.ontoaxis.basic.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.repository.impl.DictionaryStore;
import io.ontoaxis.basic.service.DictionaryService;
import io.ontoaxis.basic.service.SystemParameterService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维护字典聚合和固定版本，发布过的编码只能停用，普通编辑不会改变已有计算快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultDictionaryService implements DictionaryService {

	private final DictionaryStore dictionaryStore;

	private final SystemParameterService systemParameterService;

	/**
	 * @param dictionaryStore 字典存储
	 * @param systemParameterService 当前选项数量上限
	 */
	public DefaultDictionaryService(DictionaryStore dictionaryStore, SystemParameterService systemParameterService) {
		this.dictionaryStore = dictionaryStore;
		this.systemParameterService = systemParameterService;
	}

	@Override
	public AccessPage<DictionaryDTO> findDictionaries(String query, int page, int pageSize) {
		PageRequest.validateSearch(query, page, pageSize);
		return this.dictionaryStore.findDictionaries(query.strip(), page, pageSize);
	}

	@Override
	public List<DictionaryItemDTO> findOptions(String id) {
		SysDictionary row = this.dictionaryStore.getDictionary(id);
		return row.getEnabled() ? row.getItems().stream().filter(DictionaryItemDTO::enabled).toList() : List.of();
	}

	@Override
	@Transactional
	public DictionaryDTO create(DictionaryCommandDTO command, WriteMetadataDTO metadata) {
		validateDefinition(command);
		if (command.version() != null) {
			throw invalid("新增字典不能指定版本");
		}
		if (this.dictionaryStore.existsCode(command.code())) {
			throw conflict("字典编码已存在");
		}
		SysDictionary row = new SysDictionary();
		row.setCode(command.code());
		row.setPublishedVersion(0);
		row.setItems(List.of());
		applyDefinition(row, command);
		return this.dictionaryStore.save(row, null, metadata);
	}

	@Override
	@Transactional
	public DictionaryDTO update(String id, DictionaryCommandDTO command, WriteMetadataDTO metadata) {
		validateDefinition(command);
		SysDictionary row = getCurrentDictionary(id, command.version());
		if (!row.getCode().equals(command.code())) {
			throw invalid("字典编码不可修改");
		}
		DictionaryDTO before = this.dictionaryStore.snapshot(row);
		applyDefinition(row, command);
		if (before.equals(this.dictionaryStore.snapshot(row))) {
			return before;
		}
		return this.dictionaryStore.save(row, before, metadata);
	}

	@Override
	@Transactional
	public DictionaryDTO publish(String id, int version, WriteMetadataDTO metadata) {
		SysDictionary row = getCurrentDictionary(id, version);
		if (!row.getEnabled() || row.getItems().stream().noneMatch(DictionaryItemDTO::enabled)) {
			throw invalid("发布需要启用字典并至少启用一个选项");
		}
		if (version > 0 && row.getPublishedVersion() == version) {
			throw conflict("当前字典版本已经发布");
		}
		return this.dictionaryStore.publish(row, metadata);
	}

	@Override
	public DictionaryDTO getRelease(String id, int version) {
		return this.dictionaryStore.getRelease(id, version);
	}

	@Override
	public AccessPage<DictionaryDTO> findReleases(String id, int page, int pageSize) {
		PageRequest.validateSearch("", page, pageSize);
		return this.dictionaryStore.findReleases(id, page, pageSize);
	}

	@Override
	@Transactional
	public void delete(String id, int version, WriteMetadataDTO metadata) {
		SysDictionary row = getCurrentDictionary(id, version);
		if (row.getPublishedVersion() > 0) {
			throw conflict("字典已有发布记录，不能删除，请停用");
		}
		this.dictionaryStore.delete(row, metadata);
	}

	/**
	 * @param id 字典标识
	 * @param version 编辑时读取的版本
	 * @return 未发生变更的字典
	 */
	private SysDictionary getCurrentDictionary(String id, Integer version) {
		SysDictionary row = this.dictionaryStore.getDictionary(id);
		if (!row.getVersion().equals(version)) {
			throw conflict("字典已被修改，请刷新后重试");
		}
		return row;
	}

	/**
	 * @param command 完整字典定义
	 */
	private void validateDefinition(DictionaryCommandDTO command) {
		if (command == null || command.code() == null || !command.code().matches("[a-z][a-z0-9_-]{0,63}")
				|| !isValidDisplay(command.name(), command.sortOrder()) || command.items().size() > 200) {
			throw invalid("字典编码、名称、排序或选项数量不正确");
		}
	}

	/**
	 * @param name 展示名称
	 * @param sortOrder 排序值
	 * @return 名称和排序是否符合定义
	 */
	private boolean isValidDisplay(String name, int sortOrder) {
		return name != null && !name.isBlank() && name.length() <= 80 && sortOrder >= 0 && sortOrder <= 100000;
	}

	/**
	 * 所有历史发布项由后续发布完整保留，核对最近一次发布即可覆盖历史引用。
	 * @param row 当前聚合
	 * @param command 完整替换输入
	 */
	private void applyDefinition(SysDictionary row, DictionaryCommandDTO command) {
		Map<String, String> existing = row.getItems()
			.stream()
			.collect(Collectors.toMap(DictionaryItemDTO::id, DictionaryItemDTO::code));
		Set<String> codes = new HashSet<>();
		Set<String> retained = new HashSet<>();
		List<DictionaryItemDTO> items = new ArrayList<>();
		for (DictionaryItemDTO item : command.items()) {
			if (item.code() == null || !item.code().matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}")
					|| !isValidDisplay(item.name(), item.sortOrder())) {
				throw invalid("字典项编码、名称或排序不正确");
			}
			if (!codes.add(item.code())) {
				throw invalid("字典项编码不能重复");
			}
			String id = item.id();
			if (id == null) {
				if (existing.containsValue(item.code())) {
					throw invalid("已有字典项必须保留原标识");
				}
				id = UUID.randomUUID().toString();
			}
			else if (!item.code().equals(existing.get(id)) || !retained.add(id)) {
				throw invalid("字典项标识无效或编码已更改");
			}
			items.add(new DictionaryItemDTO(id, item.code(), item.name().strip(), item.enabled(), item.sortOrder()));
		}
		if (items.size() > retained.size()) {
			int limit = this.systemParameterService.getDictionaryItemLimit();
			if (items.size() > limit) {
				throw invalid("每个字典最多允许 " + limit + " 个选项");
			}
		}
		if (row.getPublishedVersion() > 0 && retained.size() < existing.size()) {
			DictionaryDTO release = this.dictionaryStore.getRelease(row.getId(), row.getPublishedVersion());
			if (release.items().stream().anyMatch(item -> !retained.contains(item.id()))) {
				throw conflict("已发布的字典项不能删除，请停用");
			}
		}
		items.sort(Comparator.comparingInt(DictionaryItemDTO::sortOrder).thenComparing(DictionaryItemDTO::code));
		row.setItems(List.copyOf(items));
		row.setEnabled(command.enabled());
		row.setName(command.name().strip());
		row.setSortOrder(command.sortOrder());
	}

	/**
	 * @param message 拒绝原因
	 * @return 字典输入错误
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
