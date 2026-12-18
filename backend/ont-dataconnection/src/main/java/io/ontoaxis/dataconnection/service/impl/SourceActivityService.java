package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.dto.SourceActivityDTO;
import io.ontoaxis.dataconnection.entity.OntSourceActivity;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.SourceActivityRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按来源记录业务历史，配置和原始表变更随对应业务事务一起提交，远程检查结束后单独记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceActivityService {

	private final Optional<DataSourceRepository> sources;

	private final Optional<SourceActivityRepository> history;

	public SourceActivityService(Optional<DataSourceRepository> sources, Optional<SourceActivityRepository> history) {
		this.sources = sources;
		this.history = history;
	}

	private BusinessException unavailable() {
		return new BusinessException(503, "HISTORY_UNAVAILABLE", "来源历史不可用");
	}

	/** 明确登记操作种类，不接收客户端日志文本。 */
	void change(AuthenticatedIdentity actor, DataSourceDTO source, String action, String detail) {
		record(actor, source.id(), source.version(), "CHANGE", action, detail, true, 0);
	}

	/** 字段数及路径来自已核实的登记。 */
	void table(AuthenticatedIdentity actor, String id, long version, String action, String detail) {
		record(actor, id, version, "TABLE", action, detail, true, 0);
	}

	private void record(AuthenticatedIdentity actor, String id, long version, String category, String action,
			String detail, boolean success, long elapsed) {
		var activity = new OntSourceActivity(id, version,
				actor == null ? "定时同步" : actor.recordName() == null ? actor.subject() : actor.recordName(), category,
				action, detail, success, elapsed);
		RecordAuditUtils.created(activity, actor);
		history.orElseThrow(this::unavailable).save(activity);
	}

	/** 使用检查开始时的配置版本，过期结果不会被当作当前状态。 */
	@Transactional
	public void health(AuthenticatedIdentity actor, DataSourceDTO source, String result, boolean success,
			long elapsed) {
		record(actor, source.id(), source.version(), "HEALTH", "测试连接", result, success, elapsed);
	}

	/** 先校验负责人，仅在该来源内分页。 */
	@Transactional(readOnly = true)
	public AccessPage<SourceActivityDTO> list(AuthenticatedIdentity actor, String sourceId, String category, int page,
			int size) {
		String id = UuidIdentifier.normalize(sourceId);
		if (!List.of("CHANGE", "HEALTH", "TABLE").contains(category))
			throw new BusinessException(400, "INVALID_HISTORY_CATEGORY", "未知的日志类型");
		if (sources.orElseThrow(this::unavailable)
			.findByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject())
			.isEmpty())
			throw new BusinessException(404, "SOURCE_MISSING", "数据源不存在");
		var result = history.orElseThrow(this::unavailable)
			.findBySourceIdAndCategoryOrderByOccurredAtDescIdDesc(id, category, PageRequest.of(page - 1, size));
		return new AccessPage<>(result.map(OntSourceActivity::view).getContent(), result.getTotalElements());
	}

}
