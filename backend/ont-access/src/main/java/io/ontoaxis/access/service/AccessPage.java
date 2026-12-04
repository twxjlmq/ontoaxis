package io.ontoaxis.access.service;

import java.util.List;

/**
 * 提供有界分页查询结果。
 *
 * @param <T> 当前页业务投影类型
 * @param items 当前页结果，已受分页限制
 * @param total 匹配搜索条件的总数量
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record AccessPage<T>(List<T> items, long total) {
}
