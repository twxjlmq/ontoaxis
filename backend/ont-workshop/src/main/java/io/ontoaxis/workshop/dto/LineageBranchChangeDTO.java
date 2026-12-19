package io.ontoaxis.workshop.dto;

/**
 * 一条工作稿函数引用变更。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageBranchChangeDTO(String kind, String resourceId, long baseVersion, String functionId,
		long fromVersion, long toVersion) {

}
