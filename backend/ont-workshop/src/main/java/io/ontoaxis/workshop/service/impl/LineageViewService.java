package io.ontoaxis.workshop.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.service.LineageVisibility;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.workshop.dto.LineageLayoutDTO;
import io.ontoaxis.workshop.dto.LineageViewDTO;
import io.ontoaxis.workshop.repository.impl.JooqLineageViewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对每个节点重新授权，缺少任一资源时不返回标题、位置、批注或隐藏资源标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LineageViewService {

	private static final SafeLogger LOG = SafeLogger.getLogger(LineageViewService.class);

	private final LineageVisibility visibility;

	private final JooqLineageViewRepository repository;

	/**
	 * @param visibility 工作流资源可见性
	 * @param repository 个人视图及版本
	 */
	public LineageViewService(LineageVisibility visibility, JooqLineageViewRepository repository) {
		this.visibility = visibility;
		this.repository = repository;
	}

	/**
	 * @param grant 当前主体
	 * @param page 页码
	 * @param id 画面标识，空表示最新列表
	 * @return 当前可打开的画面，本人不可用的画面仅保留删除所需信息
	 */
	@Transactional(readOnly = true)
	public List<LineageViewDTO> list(EffectiveAuthorizationDTO grant, String id, int page) {
		io.ontoaxis.core.pagination.PageRequest.validateSearch("", page, 20);
		var keys = visibility.keys(grant);
		var rows = repository.list(grant.identity(), id.isEmpty() ? null : UuidIdentifier.parse(id), page, keys);
		if (rows.isEmpty())
			return List.of();

		var result = new ArrayList<LineageViewDTO>();
		for (var row : rows) {
			if (allowed(row.layout(), keys))
				result.add(row);
			else if (row.owned())
				result.add(new LineageViewDTO(row.id(), row.version(), "部分资源不可见", null, true, "", row.createdAt(),
						row.creator()));
		}
		LOG.debug("查询工作流视图 history={} rows={}", !id.isEmpty(), result.size());
		return result;
	}

	/**
	 * @param grant 当前授权
	 * @param id 标识，新画面传空
	 * @param version 基线版本
	 * @param title 名称
	 * @param layout 画面
	 * @param recipient 同身份源只读接收人
	 * @return 追加的新修订
	 */
	@Transactional
	public LineageViewDTO save(EffectiveAuthorizationDTO grant, String id, long version, String title,
			LineageLayoutDTO layout, String recipient) {
		if (id.isEmpty() != (version == 0) || version < 0 || version == Long.MAX_VALUE || title.isBlank()
				|| hasControlCharacters(title) || hasControlCharacters(recipient)
				|| !recipient.equals(recipient.strip()) || recipient.equals(grant.identity().subject())
				|| !valid(layout))
			throw new BusinessException(422, "VIEW_INVALID", "请检查画面、版本、接收人和批注");
		if (!allowed(layout, visibility.keys(grant))) {
			LOG.warn("拒绝保存已失效的画面 version={}", version);
			throw new BusinessException(403, "VIEW_SCOPE", "视图中有不可访问的资源");
		}
		UUID key = version == 0 ? UUID.randomUUID() : UuidIdentifier.parse(id);
		var saved = repository.append(grant.identity(), key, version, title.strip(), layout, recipient);
		LOG.info("保存工作流视图 view={} version={} shared={}", key, saved.version(), !recipient.isEmpty());
		return saved;
	}

	/**
	 * @param grant 当前授权
	 * @param id 画面标识
	 * @param version 当前版本
	 */
	@Transactional
	public void delete(EffectiveAuthorizationDTO grant, String id, long version) {
		if (version <= 0 || version == Long.MAX_VALUE)
			throw new BusinessException(422, "VIEW_INVALID", "版本无效");
		var removed = repository.append(grant.identity(), UuidIdentifier.parse(id), version, "", null, "");
		LOG.info("移除工作流视图 view={} version={}", removed.id(), removed.version());
	}

	private boolean allowed(LineageLayoutDTO layout, Set<String> keys) {
		return layout.entries().stream().allMatch(node -> node.note() != null || keys.contains(node.key()));
	}

	private boolean valid(LineageLayoutDTO layout) {
		if (layout.entries() == null || layout.entries().isEmpty() || layout.entries().size() > 150
				|| layout.width() != 216 && layout.width() != 280 || layout.mode() == null
				|| layout.mode().length() > 32 || hasControlCharacters(layout.mode()))
			return false;
		var viewport = layout.viewport();
		if (viewport != null && (!coordinate(viewport.x()) || !coordinate(viewport.y())
				|| !(viewport.zoom() >= 0.12 && viewport.zoom() <= 1.8)))
			return false;
		var seen = new HashSet<String>();
		for (var node : layout.entries()) {
			if (node == null || node.key() == null || node.key().length() > 512 || !seen.add(node.key())
					|| !coordinate(node.x()) || !coordinate(node.y()))
				return false;
			if (node.color() != null
					&& !Set.of("primary", "success", "warning", "danger", "info").contains(node.color()))
				return false;
			if (node.note() != null && (!node.key().matches("TEXT:[0-9a-f-]{36}") || node.note().isBlank()
					|| node.note().length() > 360 || node.note().indexOf(0) >= 0))
				return false;
		}
		return true;
	}

	private boolean hasControlCharacters(String value) {
		return value.chars().anyMatch(Character::isISOControl);
	}

	private boolean coordinate(double value) {
		return Math.abs(value) < 1e7;
	}

}
