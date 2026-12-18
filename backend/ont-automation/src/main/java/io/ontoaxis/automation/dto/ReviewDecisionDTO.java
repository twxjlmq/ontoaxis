package io.ontoaxis.automation.dto;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 审核后仅根据绑定的请求标识及原始身份回调。
 *
 * @param applicant 申请人
 * @param executionStatus 动作执行状态
 * @author 乌草坡
 * @since 0.1.0
 */
public record ReviewDecisionDTO(AuthenticatedIdentity applicant, String executionStatus) {
}
