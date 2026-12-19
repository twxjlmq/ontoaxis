package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 行条件组。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityGroupDTO(String match, List<ObjectSecurityConditionDTO> conditions) {
}
