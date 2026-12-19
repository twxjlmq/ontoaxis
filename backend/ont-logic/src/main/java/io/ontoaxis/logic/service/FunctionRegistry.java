package io.ontoaxis.logic.service;

import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.object.dto.ObjectQueryDTO;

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

	/**
	 * 校验绑定时的集合类型和函数声明，集合条件在执行时才确定。
	 * @param actor 函数调用主体
	 * @param id 函数标识
	 * @param release 正数发布版号
	 * @param names 全部绑定名，包含对象集合
	 * @param constants 已知常量
	 * @param setTypes 参数名到已绑定对象类型标识
	 * @return 固定发布版本的输出类型
	 */
	String validateInputs(AuthenticatedIdentity actor, String id, long release, Set<String> names,
			Map<String, String> constants, Map<String, String> setTypes);

	/**
	 * 对象集合的类型来自函数定义，调用方只提供集合查询条件。
	 * @param actor 函数调用主体
	 * @param id 函数标识
	 * @param release 正数发布版号
	 * @param inputs 除对象集合外的输入值
	 * @param caller 服务端确定的调用来源
	 * @param objectSets 参数名到集合查询条件
	 * @return 受限的计算结果和运行摘要
	 */
	LogicResultDTO execute(AuthenticatedIdentity actor, String id, long release, Map<String, String> inputs,
			LogicCaller caller, Map<String, ObjectQueryDTO> objectSets);

}
