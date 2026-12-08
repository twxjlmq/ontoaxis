package io.ontoaxis.platform.security.identity;

import java.time.Duration;
import io.ontoaxis.platform.web.BusinessException;

/**
 * 限制同一次范围计算或配置核实连续调用身份平台的总耗时，不建立线程池或重试队列。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DirectoryLookupBudget {

	private final long startedAt = System.nanoTime();

	private final long timeoutNanos = Duration.ofSeconds(10).toNanos();

	/** 在每次目录请求前后检查时间预算；在途请求仍受出站HTTP超时保护。 */
	public void check() {
		if (System.nanoTime() - this.startedAt >= this.timeoutNanos)
			throw new BusinessException(503, "DIRECTORY_TIMEOUT", "身份目录核实超时，请稍后重试");
	}

}
