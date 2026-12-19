package io.ontoaxis.object.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;

/**
 * 动作执行和审批回调。自动化按原始请求幂等执行，审核决定只由服务端审批凭证提供。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ActionExecutionService {

	/**
	 * 查询原先已提交且绑定了审批的动作，禁止按当前定义重算请求。
	 * @param actor 规则负责人
	 * @param actionId 动作标识
	 * @param version 原始动作版本
	 * @param requestId 已确认生成待办的请求
	 * @return 当前执行状态
	 */
	default String approvalStatus(AuthenticatedIdentity actor, String actionId, long version, String requestId) {
		return automatedRun(actor, actionId, version, requestId).status();
	}

	/**
	 * @return 已校验主体、动作和版本的运行记录，供后续步骤延续同一对象的写入版本
	 */
	ActionRunDTO automatedRun(AuthenticatedIdentity actor, String actionId, long version, String requestId);

	/**
	 * 恢复时根据原版本重建请求，不允许用新版本的参数或目标规则代替。
	 * @param actor 规则负责人
	 * @param actionId 动作标识
	 * @param version 规则固定版本
	 * @return 指定发布版本的定义，首次提交仍需检查当前版本
	 */
	ActionDefinitionDTO publishedDefinition(AuthenticatedIdentity actor, String actionId, long version);

	/**
	 * @param actor 执行主体
	 * @param actionId 动作标识
	 * @param version 调用方固定的发布版本
	 * @return 当前可执行且与指定版本一致的动作定义
	 */
	ActionDefinitionDTO requireDefinition(AuthenticatedIdentity actor, String actionId, long version);

	/**
	 * @param actor 执行主体
	 * @param actionId 动作标识
	 * @param request 绑定了对象与动作预期版本的命令
	 * @return 只读预检查结果，不创建待办
	 */
	ActionResultDTO preview(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request);

	/**
	 * @param actor 原发起人
	 * @param requestId 运行请求标识
	 * @return 按当前可见性解析的执行记录
	 */
	ActionRunDTO detail(AuthenticatedIdentity actor, String requestId);

	/**
	 * 用户确认后的手工提交，仍按当前授权、版本和审核规则执行。
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param request 含幂等标识与对象版本的命令
	 * @return 当前执行记录或待审核的请求
	 */
	ActionRunDTO execute(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request);

	/**
	 * 由自动化运行记录管理可重试故障，提交成功或已产生待办时复用原动作记录。
	 * @param actor 规则固定的执行主体
	 * @param actionId 动作标识
	 * @param request 同一运行每次重试须保持请求标识和内容一致
	 * @return 执行结果或待审请求
	 */
	ActionRunDTO submitAutomated(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request);

	/**
	 * 批准后以原发起人重新执行，拒绝时终结请求，重复回调返回已保存的结论。
	 * @param actor 审批单绑定的原发起人
	 * @param requestId 已审核的请求标识
	 * @return 对象侧的执行记录
	 */
	ActionRunDTO resume(AuthenticatedIdentity actor, String requestId);

}
