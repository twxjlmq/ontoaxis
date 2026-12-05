package io.ontoaxis.system.service;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.repository.OperationAuditRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在调用方已有事务中同步记录普通管理审计，失败回滚业务，禁止静默丢弃或截断快照。
 * <p>
 * 快照仅接受根JSON对象，按UTF8编码逐份限制容量；序列化器不依赖Web自动配置。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultOperationAuditService implements OperationAuditService {

	private static final int MAX_SNAPSHOT_BYTES = 131072;

	private final OperationAuditRepository operationAuditRepository;

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	/**
	 * 创建同步事务审计服务。
	 * @param operationAuditRepository 审计持久化边界
	 */
	public DefaultOperationAuditService(OperationAuditRepository operationAuditRepository) {
		this.operationAuditRepository = operationAuditRepository;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void recordOperation(OperationAuditEvent event) {
		if (event == null) {
			throw new BusinessException(400, "INVALID_AUDIT", "操作审计不能为空");
		}
		this.operationAuditRepository.insertOperation(event, serializeSnapshot(event.previousState()),
				serializeSnapshot(event.resultingState()));
	}

	/**
	 * 将白名单对象序列化为有界JSON，保留null属性。
	 * @param snapshot 调用方筛选后的字段，可为空
	 * @return JSON对象字符串，缺少快照时为空
	 */
	private String serializeSnapshot(Map<String, Object> snapshot) {
		if (snapshot == null) {
			return null;
		}
		byte[] json;
		try {
			json = this.jsonMapper.writeValueAsBytes(snapshot);
			if (!this.jsonMapper.readTree(json).isObject()) {
				throw new BusinessException(400, "INVALID_AUDIT_SNAPSHOT", "审计快照必须为JSON对象");
			}
		}
		catch (JacksonException exception) {
			throw new BusinessException(400, "INVALID_AUDIT_SNAPSHOT", "审计快照无法序列化");
		}
		if (json.length > MAX_SNAPSHOT_BYTES) {
			throw new BusinessException(400, "AUDIT_SNAPSHOT_TOO_LARGE", "审计快照超过容量限制");
		}
		return new String(json, StandardCharsets.UTF_8);
	}

}
