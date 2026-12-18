package io.ontoaxis.logic.service;

import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;

/**
 * 下游复用的只读函数入口。固定版本执行，不隐式切换到草稿或最新发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface FunctionRegistry {

	/**
	 * 校验函数执行范围、输入契约及字面量，不执行函数。
	 * @param actor 函数调用主体
	 * @param id 函数标识
	 * @param release 正数发布版号
	 * @param names 全部输入绑定的名称
	 * @param constants 不依赖事件的输入值
	 * @return 固定版本的输出类型
	 */
	String validateInputs(AuthenticatedIdentity actor, String id, long release, Set<String> names,
			Map<String, String> constants);

	/**
	 * @param actor 可信入口确认的执行主体，须具备函数读取和执行权限
	 * @param id 函数标识
	 * @param release 正数发布版号
	 * @param inputs 按参数名传入的类型化文本
	 * @param caller 调用模块在服务端确定的来源
	 * @return 确定性结果和可定位的运行摘要
	 */
	LogicResultDTO execute(AuthenticatedIdentity actor, String id, long release, Map<String, String> inputs,
			LogicCaller caller);

}
