package io.ontoaxis.platform.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 记录变更的有限运行日志，不依赖审计标识，不输出业务快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class LoggingDataChangeConsumer implements DataChangeConsumer {

	private static final Logger logger = LoggerFactory.getLogger(LoggingDataChangeConsumer.class);

	@Override
	public void accept(DataChangeEvent change) {
		logger.info("业务变更已完成 resourceType={} operation={}", change.metadata().resourceType(),
				change.metadata().operation());
	}

}
