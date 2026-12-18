package io.ontoaxis.basic.event;

/**
 * 站内消息白名单，只有当前仍然有效的角色授权可以展示角色名。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum NotificationKind {

	ROLE_ASSIGNED("已分配新角色", "你已获得“%s”角色。刷新权限与菜单后，可查看当前可用功能。"),
	ROLE_REVOKED("角色授权已撤销", "你的一项角色授权已撤销。刷新权限与菜单后，可查看当前可用功能。"),
	TOKEN_CREATED("已创建个人令牌", "你的账号创建了一个个人访问令牌。如非本人操作，请立即撤销该令牌并联系管理员。"),
	TOKEN_ROTATED("已轮换个人令牌", "你的个人访问令牌已轮换，旧令牌已失效。请及时更新使用该令牌的应用。"),
	TOKEN_REVOKED("已撤销个人令牌", "你的一个个人访问令牌已撤销，使用该令牌的应用将无法继续访问。"), AUTOMATION("自动化通知", "你设置的自动化已触发。");

	private final String title;

	private final String content;

	/**
	 * @param title 通用标题
	 * @param content 正文模板
	 */
	NotificationKind(String title, String content) {
		this.title = title;
		this.content = content;
	}

	/**
	 * @return 不含资源详情的通用标题
	 */
	public String title() {
		return this.title;
	}

	/**
	 * @param roleName 本次读取已通过授权检查的角色名称
	 * @return 站内消息正文
	 */
	public String content(String roleName) {
		return this == ROLE_ASSIGNED ? this.content.formatted(roleName) : this.content;
	}

}
