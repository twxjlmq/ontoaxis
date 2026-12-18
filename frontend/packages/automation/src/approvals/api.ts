import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    list,
    record,
    integer,
    string,
    boolean,
} from '@ontoaxis/web'
type Schema = components['schemas']
export type Review =
    | (Schema['ActionReviewVO'] & { source: 'action' })
    | (Schema['AutomationApprovalVO'] & { source: 'automation' })
const base = {
    action: '/api/automation/action-review',
    automation: '/api/automation/approval',
}
export const status: Record<string, string> = {
    PENDING: '待审批',
    APPROVED: '已通过',
    REJECTED: '已拒绝',
}
export const execution: Record<string, string> = {
    PENDING: '待执行',
    SUCCEEDED: '已执行',
    FAILED: '执行失败',
    REJECTED: '已拒绝',
    QUEUED: '排队中',
    RUNNING: '执行中',
    SKIPPED: '已跳过',
    RETRY: '待重试',
    DEAD: '执行失败',
}
function parseDecision(value: unknown): Schema['ApprovalDecisionVO'] {
    const row = record(value)
    return {
        subject: string(row.subject),
        name: string(row.name),
        approve: boolean(row.approve),
        comment: string(row.comment),
        decidedAt: string(row.decidedAt),
    }
}
function parseReview(value: unknown, source: Review['source']): Review {
    const row = record(value)
    const approval = string(row.status),
        outcome = string(row.executionStatus)
    if (!Object.hasOwn(status, approval) || !Object.hasOwn(execution, outcome))
        throw new Error('Invalid decision')
    const common = {
        id: string(row.id),
        applicant: string(row.applicant),
        status: approval,
        createTime: string(row.createTime),
        canDecide: boolean(row.canDecide),
        executionStatus: outcome,
    }
    if (source === 'automation') {
        return {
            ...common,
            source,
            ruleName: string(row.ruleName),
            stepName: string(row.stepName),
            triggerType: string(row.triggerType),
            followingSteps: list(row.followingSteps, string),
            runId: string(row.runId),
            release: integer(row.release),
            level: integer(row.level),
            levels: integer(row.levels),
            decisions: list(row.decisions, parseDecision),
        }
    }
    return {
        ...common,
        source,
        name: string(row.name),
        comment: string(row.comment),
        summary: string(row.summary),
        executionMessage: string(row.executionMessage),
    }
}
export async function fetchApprovals(
    source: Review['source'],
    page: number,
    signal: AbortSignal
) {
    const r = record(
        await requestJson(
            base[source] + '/list?page=' + page + '&pageSize=20',
            undefined,
            { signal }
        )
    )
    return {
        items: list(r.items, (item) => parseReview(item, source)),
        total: integer(r.total),
    }
}
export function decide(review: Review, body: Schema['ReviewDecisionVO']) {
    return requestJson(
        base[review.source] + '/' + encodeURIComponent(review.id) + '/decide',
        body
    )
}
