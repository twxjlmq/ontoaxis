package io.ontoaxis.basic.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.ontoaxis.core.audit.OperationAuditService;
import io.ontoaxis.core.dto.OperationAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.repository.OperationAuditRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 独立记录辅助审计；由提交后的消费者调用，失败仅回滚本次审计写入，不影响业务。
 * <p>
 * 直接调用者仍会收到审计异常，变更监听入口负责故障隔离。快照仅接受根JSON对象，按UTF8编码逐份限制容量；序列化器不依赖Web自动配置。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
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
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recordOperation(OperationAuditDTO audit) {
		if (audit == null) {
			throw new BusinessException(400, "INVALID_AUDIT", "操作审计不能为空");
		}
		this.operationAuditRepository.insertOperation(audit, serializeSnapshot(audit.previousState()),
				serializeSnapshot(audit.resultingState()));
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
