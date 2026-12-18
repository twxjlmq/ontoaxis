package io.ontoaxis.dataconnection.entity;

import io.swagger.v3.oas.annotations.media.Schema;

/** 原件生命周期，删除中仍占用存储额度。 */
@Schema(enumAsRef = true, description = "接入原件状态")
public enum SourceFileState {

	UPLOADING, READY, BOUND, REMOVING, REMOVED

}
