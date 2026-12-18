package io.ontoaxis.object.dto;

import java.util.Map;

/**
 * 仅限单批的候选关系。
 *
 * @param source 规范化来源业务键
 * @param target 规范化目标业务键
 * @param attributes 从映射列提取的属性
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkStageDTO(String source, String target, Map<String, String> attributes) {
}
