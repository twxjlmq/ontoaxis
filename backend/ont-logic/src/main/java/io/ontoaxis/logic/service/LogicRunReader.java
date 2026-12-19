package io.ontoaxis.logic.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicRunDTO;

/**
 * 供授权调用者按记录标识核实函数运行结果，不保留原始参数和值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LogicRunReader {

	/**
	 * @param actor 当前访问者
	 * @param runId 运行标识
	 * @return 可见函数的运行摘要
	 */
	LogicRunDTO detail(AuthenticatedIdentity actor, String runId);

}
