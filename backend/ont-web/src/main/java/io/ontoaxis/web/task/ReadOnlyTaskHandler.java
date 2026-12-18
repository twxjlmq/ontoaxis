package io.ontoaxis.web.task;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 只读、可重复执行的有界任务。每阶段均重新校验身份、权限及输入版本。 禁止在此端口提交业务写入或发起有副作用的远程调用。
 */
public interface ReadOnlyTaskHandler {

	/**
	 * @return 包含拥有模块的稳定任务类型
	 */
	String type();

	/**
	 * @return 展示名称
	 */
	String name();

	/**
	 * @return 当前支持的版本化输入引用
	 */
	String inputRef();

	/**
	 * @return 按执行顺序排列的阶段名
	 */
	java.util.List<String> stages();

	/** 执行一个可中断边界内的读取，返回受控结果摘要。 */
	String execute(AuthenticatedIdentity owner, int step);

}
