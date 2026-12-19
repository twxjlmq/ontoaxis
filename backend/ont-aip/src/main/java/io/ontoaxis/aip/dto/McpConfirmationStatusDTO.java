package io.ontoaxis.aip.dto;

/**
 * 动作确认或审批状态
 *
 * @param id 确认标识
 * @param status 等待确认、已拒绝、已过期或动作执行状态
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpConfirmationStatusDTO(String id, String status) {

}
