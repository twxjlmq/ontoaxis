package io.ontoaxis.workshop.dto;

/**
 * 工作稿中存在新发布版本的函数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageBranchCandidateDTO(String kind, String resourceId, long baseVersion, String functionId,
		long fromVersion, long toVersion, boolean compatible, String reason) {

}
