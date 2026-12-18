package io.ontoaxis.automation.service;

/**
 * 受控调度入口，无外部指定身份、规则或任意执行参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AutomationService {

	/** 处理一轮有限批次的事件和持久运行。 */
	void dispatch();

}
