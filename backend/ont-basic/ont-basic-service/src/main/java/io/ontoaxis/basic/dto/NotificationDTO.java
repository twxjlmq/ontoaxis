package io.ontoaxis.basic.dto;

import java.time.OffsetDateTime;
import io.ontoaxis.basic.event.NotificationKind;

/**
 * 站内消息查询投影，列表不加载源资源名称。
 *
 * @param id 消息标识
 * @param kind 事件类型
 * @param sentAt 投递时间
 * @param readAt 首次阅读时间
 * @param roleName 详情中仍可见的角色名
 * @param automationText 详情中规则负责人自行配置的提示
 * @author 乌草坡
 * @since 0.1.0
 */
public record NotificationDTO(String id, NotificationKind kind, OffsetDateTime sentAt, OffsetDateTime readAt,
		String roleName, String automationText) {
}
