package io.ontoaxis.web.task;

import io.swagger.v3.oas.annotations.media.Schema;

/** 持久任务状态，失联且无法确认结果时单独标记。 */
@Schema(description = "任务状态", enumAsRef = true)
public enum TaskState {

	QUEUED, RUNNING, CANCEL_REQUESTED, CANCELLED, SUCCEEDED, FAILED, TIMED_OUT, UNKNOWN

}
