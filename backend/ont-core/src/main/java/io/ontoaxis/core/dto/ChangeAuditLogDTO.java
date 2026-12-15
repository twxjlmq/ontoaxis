package io.ontoaxis.core.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 承载一次普通管理操作的审计信息，供不同业务模块向统一审计服务提交筛选后的事实。
 * <p>
 * 调用方从可信安全上下文或初始化流程取得操作者，不接受客户端自报审计主体。 快照只包含明确允许的业务字段；不传密码、令牌、完整请求或完整claims。
 * null快照表示未采集或该方向没有资源，不伪造未知的历史状态。
 * </p>
 *
 * @param resourceType 稳定资源类型，例如ROLE、MENU或DICTIONARY
 * @param resourceId 资源字符串标识，不要求所有业务资源都采用UUID
 * @param operation 稳定操作编码
 * @param actor 可信操作者身份，仅匿名登录失败可为空
 * @param summary 可公开的简短操作说明
 * @param previousState 变更前筛选快照，可为空；Map字段值允许为null
 * @param resultingState 变更后筛选快照，可为空；Map字段值允许为null
 * @param targetIdentity 涉及成员授权时的目标身份，其他操作可为空
 * @param resourceVersion 业务资源版本，未使用版本的资源可为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChangeAuditLogDTO(String resourceType, String resourceId, String operation, AuthenticatedIdentity actor,
		String summary, Map<String, Object> previousState, Map<String, Object> resultingState,
		AuthenticatedIdentity targetIdentity, Long resourceVersion) {

	/**
	 * 验证审计信息形状并复制快照外层集合，由独立审计用例序列化。
	 */
	public ChangeAuditLogDTO {
		requireCode(resourceType, "资源类型");
		requireText(resourceId, 255, "资源标识");
		requireCode(operation, "操作编码");
		if (actor != null || !"SESSION".equals(resourceType) || !"LOGIN_FAILURE".equals(operation)) {
			requireIdentity(actor, "操作者");
		}
		requireText(summary, 512, "操作说明");
		if (targetIdentity != null) {
			requireIdentity(targetIdentity, "目标身份");
		}
		if (resourceVersion != null && resourceVersion < 0) {
			throw new IllegalArgumentException("审计资源版本不能为负数");
		}
		previousState = copySnapshot(previousState);
		resultingState = copySnapshot(resultingState);
	}

	/**
	 * 校验受控资源和操作编码，允许未来模块定义新编码而不修改公共枚举。
	 * @param value 编码值
	 * @param label 不包含请求内容的字段说明
	 */
	private static void requireCode(String value, String label) {
		if (value == null || !value.matches("[A-Z][A-Z0-9_]{0,63}")) {
			throw new IllegalArgumentException(label + "必须为不超过64字符的大写稳定编码");
		}
	}

	/**
	 * 校验必要文本长度及控制字符，不将非法原文加入异常。
	 * @param value 字段值
	 * @param maxLength 最大字符数
	 * @param label 安全字段说明
	 */
	private static void requireText(String value, int maxLength, String label) {
		if (value == null || value.isBlank() || value.length() > maxLength
				|| value.chars().anyMatch(Character::isISOControl)) {
			throw new IllegalArgumentException(label + "为空、过长或包含控制字符");
		}
	}

	/**
	 * 验证身份引用的基本形状，不承担OIDC签名验证或业务权限判定。
	 * @param identity 已验证身份
	 * @param label 安全字段说明
	 */
	private static void requireIdentity(AuthenticatedIdentity identity, String label) {
		if (identity == null) {
			throw new IllegalArgumentException(label + "不能为空");
		}
		requireText(identity.issuer(), 512, label + "签发者");
		requireText(identity.subject(), 255, label + "主体");
	}

	/**
	 * 固定快照外层字段集合，保留合法null值。
	 * @param snapshot 模块筛选后的JSON对象，未采集时为空
	 * @return 不可修改的外层Map，或null
	 */
	private static Map<String, Object> copySnapshot(Map<String, Object> snapshot) {
		if (snapshot == null) {
			return null;
		}
		for (String key : snapshot.keySet()) {
			requireText(key, 128, "快照字段名");
		}
		return Collections.unmodifiableMap(new LinkedHashMap<>(snapshot));
	}
}
