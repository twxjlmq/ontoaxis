import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    parseRecordAudit,
    string,
    nullableString,
    boolean,
    integer,
    list,
} from '@ontoaxis/web'
type Schemas = components['schemas']
export type Task = Schemas['TaskVO']
export const states: Record<Task['state'], string> = {
    QUEUED: '排队中',
    RUNNING: '执行中',
    CANCEL_REQUESTED: '终止中',
    CANCELLED: '已终止',
    SUCCEEDED: '成功',
    FAILED: '失败',
    TIMED_OUT: '超时',
    UNKNOWN: '结果待核实',
}
const base = '/api/system/task'
function parseTask(value: unknown): Task {
    const data = record(value)
    const state = string(data.state)
    if (!Object.hasOwn(states, state)) throw new Error('未知任务状态')
    return {
        id: string(data.id),
        name: string(data.name),
        state: state as Task['state'],
        stage: string(data.stage),
        progress: integer(data.progress),
        attempt: integer(data.attempt),
        version: integer(data.version),
        createdAt: string(data.createdAt),
        audit: parseRecordAudit(data.audit),
        updatedAt: string(data.updatedAt),
        startedAt: nullableString(data.startedAt ?? null),
        finishedAt: nullableString(data.finishedAt ?? null),
        errorCode: nullableString(data.errorCode ?? null),
        result: nullableString(data.result ?? null),
        history: nullableString(data.history ?? null),
        canRetry: boolean(data.canRetry),
        canCancel: boolean(data.canCancel),
    }
}
export async function fetchTasks(page: number, state: string) {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (state) params.set('state', state)
    const data = record(await requestJson(base + '/list?' + params))
    return { items: list(data.items, parseTask), total: integer(data.total) }
}
export async function fetchDetail(id: string) {
    const response = await requestJson(
        base + '/' + encodeURIComponent(id) + '/detail'
    )
    return parseTask(response)
}
export async function checkDirectory(requestKey: string) {
    const body: Schemas['TaskSubmissionVO'] = { requestKey }
    return parseTask(await requestJson(base + '/directory-check', body))
}
export async function changeTask(row: Task, action: 'retry' | 'cancel') {
    const body: Schemas['TaskVersionVO'] = { version: row.version }
    const response = await requestJson(
        base + '/' + encodeURIComponent(row.id) + '/' + action,
        body
    )
    return parseTask(response)
}
