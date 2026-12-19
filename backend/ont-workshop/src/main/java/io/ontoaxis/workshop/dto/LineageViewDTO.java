package io.ontoaxis.workshop.dto;

import java.time.Instant;

/**
 * 按请求身份过滤后的画面修订。
 *
 * @param id 画面编号
 * @param version 修订
 * @param title 标题
 * @param layout 布局
 * @param owned 是否本人
 * @param recipient 接收人
 * @param createdAt 保存时间
 * @param creator 保存人
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageViewDTO(String id, long version, String title, LineageLayoutDTO layout, boolean owned,
		String recipient, Instant createdAt, String creator) {
}
