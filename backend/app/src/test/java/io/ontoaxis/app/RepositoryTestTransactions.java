package io.ontoaxis.app;

import java.util.function.Supplier;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 为仓储技术契约测试提供调用方事务；生产事务仍仅由 Service 方法声明。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class RepositoryTestTransactions {

	private RepositoryTestTransactions() {
	}

	/**
	 * @param context 测试容器
	 * @param operation 独立持久化操作
	 */
	static void write(ApplicationContext context, Runnable operation) {
		new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
			.executeWithoutResult(status -> operation.run());
	}

	/**
	 * @param context 测试容器
	 * @param operation 返回持久化结果的操作
	 * @param <T> 结果类型
	 * @return 操作结果
	 */
	static <T> T writeResult(ApplicationContext context, Supplier<T> operation) {
		return new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
			.execute(status -> operation.get());
	}

}
