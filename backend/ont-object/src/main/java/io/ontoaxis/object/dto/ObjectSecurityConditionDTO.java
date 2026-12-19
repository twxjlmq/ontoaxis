package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象属性比较条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityConditionDTO(String property, String operator, String source, List<String> values) {
}
