package io.ontoaxis.automation.service;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 跨模块访问当前主体的自动化工作稿，调用方须验证查看和修改自动化权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AutomationDraftService {

	/**
	 * @param actor 当前主体
	 * @param id 自动化标识
	 * @param release 零为工作稿
	 * @return 本人的自动化定义
	 */
	AutomationDetailDTO detail(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 当前主体
	 * @param id 自动化标识
	 * @param version 预期工作版本
	 * @param definition 变更后的工作定义
	 * @return 保存后的工作稿，不改变订阅和发布状态
	 */
	AutomationDetailDTO save(AuthenticatedIdentity actor, String id, long version, AutomationDefinitionDTO definition);

}
