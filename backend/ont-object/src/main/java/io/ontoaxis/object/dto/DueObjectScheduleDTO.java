package io.ontoaxis.object.dto;

/**
 * 已领取的对象同步计划及其可信负责人。
 *
 * @param typeId 对象类型标识
 * @param version 计划并发版本，首次设置为零
 * @param release 固定的对象类型版本
 * @param issuer 来源身份域
 * @param subject 负责人稳定身份
 * @author 乌草坡
 * @since 0.1.0
 */
public record DueObjectScheduleDTO(String typeId, long version, long release, String issuer, String subject) {
}
