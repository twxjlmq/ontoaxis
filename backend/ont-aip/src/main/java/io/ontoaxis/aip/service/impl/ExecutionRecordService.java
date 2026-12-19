package io.ontoaxis.aip.service.impl;

import java.util.UUID;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.service.ExecutionRecorder;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.aip.repository.impl.JooqExecutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 独立短事务记录一次实际尝试，避免远程模型调用持有事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ExecutionRecordService implements ExecutionRecorder {

	private static final SafeLogger LOG = SafeLogger.getLogger(ExecutionRecordService.class);

	private final JooqExecutionRepository repository;

	/**
	 * @param repository 追踪存储
	 */
	public ExecutionRecordService(JooqExecutionRepository repository) {
		this.repository = repository;
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public ExecutionParentDTO start(ExecutionStartDTO start) {
		var parent = repository.parent(start);
		var span = UUID.randomUUID().toString();
		var position = new ExecutionParentDTO(parent == null ? UUID.randomUUID().toString() : parent.traceId(), span);
		repository.insert(start, position, parent);
		LOG.trace("开始调用 trace={} span={} kind={}", position.traceId(), span, start.kind());
		return position;
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void finish(ExecutionStartDTO start, ExecutionParentDTO position, long elapsedMs, String errorCode,
			Integer inputTokens, Integer outputTokens) {
		repository.finish(start.actor(), position, elapsedMs, errorCode, inputTokens, outputTokens);
		LOG.debug("结束调用 trace={} span={} elapsedMs={} code={}", position.traceId(), position.spanId(), elapsedMs,
				errorCode);
	}

}
