import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    nullableString,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Run = Schemas['ObjectSyncRunVO']
export type RunRequest = Schemas['ObjectSyncRequestVO']
export type Schedule = Schemas['ObjectScheduleVO']
type ScheduleWrite = Schemas['ObjectScheduleWriteVO']
const base = (typeId: string) =>
    '/api/object/sync/' + encodeURIComponent(typeId)
const schedulePath = (typeId: string) =>
    '/api/object/instance/' + encodeURIComponent(typeId) + '/schedule'
export const path = '/object/explorer'

function parseSyncRun(value: unknown): Run {
    const r = record(value)
    const status = string(r.status)
    if (
        status !== 'RUNNING' &&
        status !== 'FAILED' &&
        status !== 'CANCELLED' &&
        status !== 'SUCCEEDED'
    ) {
        throw new Error('Invalid run status')
    }
    return {
        id: string(r.id),
        typeId: string(r.typeId),
        readId: string(r.readId),
        release: integer(r.release),
        datasetId: string(r.datasetId),
        revision: integer(r.revision),
        preview: boolean(r.preview),
        cursorField: string(r.cursorField ?? ''),
        cursorValue: string(r.cursorValue ?? ''),
        retryOf: string(r.retryOf),
        status,
        startedAt: string(r.startedAt),
        finishedAt: nullableString(r.finishedAt ?? null),
        created: integer(r.created),
        updated: integer(r.updated),
        unchanged: integer(r.unchanged),
        missing: integer(r.missing),
        issues: list(r.issues, string),
        audit: parseRecordAudit(r.audit),
    }
}

export async function fetchRuns(
    typeId: string,
    page: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        base(typeId) + '/list?pageSize=10&page=' + page,
        undefined,
        { signal }
    )
    const r = record(response)
    return { items: list(r.items, parseSyncRun), total: integer(r.total) }
}
export async function startSync(typeId: string, request: RunRequest) {
    const response = await requestJson(base(typeId) + '/run', request, {
        timeoutMs: 240000,
    })
    return parseSyncRun(response)
}
export async function cancelSync(typeId: string, runId: string) {
    const response = await requestJson(
        base(typeId) + '/' + encodeURIComponent(runId) + '/cancel',
        {}
    )
    return parseSyncRun(response)
}

function schedule(value: unknown): Schedule {
    const r = record(value)
    return {
        release: integer(r.release),
        version: integer(r.version),
        intervalMinutes: integer(r.intervalMinutes),
        lastResult: string(r.lastResult),
        nextRun: nullableString(r.nextRun ?? null),
    }
}
export async function fetchSchedule(typeId: string, signal: AbortSignal) {
    const response = await requestJson(schedulePath(typeId), undefined, {
        signal,
    })
    return schedule(response)
}
export async function saveSchedule(typeId: string, body: ScheduleWrite) {
    const response = await requestJson(schedulePath(typeId) + '/update', body)
    return schedule(response)
}
