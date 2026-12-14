package io.ontoaxis.access.security.permission;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.security.context.AuthorizationMetadataContext;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Role;
import org.springframework.stereotype.Component;

/**
 * 隔离本次入口检查结果，嵌套调用完成或异常后恢复原上下文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class ThreadLocalAuthorizationMetadataContext implements AuthorizationMetadataContext {

	private final ThreadLocal<AuthorizationMetadataDTO> currentAuthorization = new ThreadLocal<>();

	@Override
	public AuthorizationMetadataDTO requireCurrent() {
		AuthorizationMetadataDTO entry = this.currentAuthorization.get();
		if (entry == null) {
			throw new IllegalStateException("缺少入口授权上下文");
		}
		return entry;
	}

	/**
	 * 绑定本次调用的授权元数据。
	 * @param entry 当前调用的授权元数据
	 * @return 外层调用的授权元数据，最外层调用返回 null
	 */
	AuthorizationMetadataDTO getAndSet(AuthorizationMetadataDTO entry) {
		AuthorizationMetadataDTO previous = this.currentAuthorization.get();
		this.currentAuthorization.set(entry);
		return previous;
	}

	/**
	 * 恢复外层调用的授权元数据，无外层调用时清理线程变量。
	 * @param previous 绑定前的授权元数据
	 */
	void restore(AuthorizationMetadataDTO previous) {
		if (previous == null) {
			this.currentAuthorization.remove();
		}
		else {
			this.currentAuthorization.set(previous);
		}
	}

}
