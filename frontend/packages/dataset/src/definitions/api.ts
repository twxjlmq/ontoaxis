import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    parseRecordAudit,
    string,
    integer,
    boolean,
    nullableString,
    list,
    HttpError,
    failureMessage,
} from '@ontoaxis/web'
type Schemas = components['schemas']
export type Summary = Schemas['DatasetSummaryVO']
export type Detail = Schemas['DatasetDetailVO']
export type Release = Schemas['DatasetReleaseVO']
export type Plan = Schemas['DatasetPlanVO']
export type Query = Schemas['DatasetQueryVO']
export type Run = Schemas['DatasetRunVO']
export type Preview = Schemas['DatasetPreviewVO']
export const path = '/dataset/definitions'
const base = '/api/dataset/definition'
const url = (id: string) => base + '/' + encodeURIComponent(id)
export const date = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
})
export function errorMessage(error: unknown) {
    if (error instanceof HttpError) {
        if (error.status === 409)
            return '数据集、来源或列约束已变化，请刷新后核对。'
        if (error.status === 422)
            return '请核对已部署的管道、列信息和筛选条件。导出需通过质量检查且不超过读取上限。'
        if (error.status === 503)
            return '来源或存储暂时不可用，请检查连接后重试。'
        if (error.status === 404)
            return '未找到可访问的数据集、管道版本或原始表。'
    }
    return failureMessage(error)
}
function summary(value: unknown): Schemas['DatasetSummaryVO'] {
    const row = record(value)
    return {
        id: string(row.id),
        name: string(row.name),
        category: string(row.category),
        grain: string(row.grain),
        description: string(row.description),
        owner: string(row.owner),
        currentVersion: integer(row.currentVersion),
        latestVersion: integer(row.latestVersion),
        version: integer(row.version),
        audit: parseRecordAudit(row.audit),
    }
}
function field(value: unknown): Schemas['DatasetFieldVO'] {
    const row = record(value)
    return {
        name: string(row.name),
        meaning: string(row.meaning),
        unit: string(row.unit),
        timeBasis: string(row.timeBasis),
        required: boolean(row.required),
        unique: boolean(row.unique),
    }
}
function run(value: unknown): Schemas['DatasetRunVO'] {
    const row = record(value)
    return {
        id: string(row.id),
        revision: integer(row.revision),
        purpose: string(row.purpose),
        scope: string(row.scope),
        status: string(row.status),
        audit: parseRecordAudit(row.audit),
        startedAt: string(row.startedAt),
        rowCount: integer(row.rowCount),
        truncated: boolean(row.truncated),
        report: string(row.report),
        retryOf: string(row.retryOf),
    }
}
function version(value: unknown): Schemas['DatasetVersionVO'] {
    const row = record(value)
    return {
        revision: integer(row.revision),
        publishedAt: string(row.publishedAt),
        audit: parseRecordAudit(row.audit),
        flowName: string(row.flowName),
        release: integer(row.release),
    }
}
function output(value: unknown): Schemas['DatasetOutputVO'] {
    const row = record(value)
    return {
        name: string(row.name),
        type: string(row.type),
        origin: string(row.origin),
    }
}
function input(value: unknown): Schemas['DatasetInputVO'] {
    const row = record(value)
    return {
        sourceId: string(row.sourceId),
        tableId: string(row.tableId),
        sourceVersion: integer(row.sourceVersion),
        fingerprint: string(row.fingerprint),
    }
}
function plan(value: unknown): Schemas['DatasetPlanVO'] {
    const row = record(value)
    return {
        flowId: string(row.flowId),
        release: integer(row.release),
        name: string(row.name),
        sql: string(row.sql),
        fields: list(row.fields, output),
        inputs: list(row.inputs, input),
    }
}
function detail(value: unknown): Schemas['DatasetDetailVO'] {
    const row = record(value)
    return {
        summary: summary(row.summary),
        revision: integer(row.revision),
        name: string(row.name),
        category: string(row.category),
        grain: string(row.grain),
        description: string(row.description),
        plan: plan(row.plan),
        fields: list(row.fields, field),
        versions: list(row.versions, version),
    }
}
function preview(value: unknown): Preview {
    const row = record(value)
    return {
        id: string(row.id),
        startedAt: string(row.startedAt),
        rows: list(row.rows, (r) => list(r, nullableString)),
        truncated: boolean(row.truncated),
        nullCounts: list(row.nullCounts, integer),
        distinctCounts: list(row.distinctCounts, integer),
        issues: list(row.issues, string),
    }
}
export async function findDatasets(
    query: string,
    page: number,
    signal: AbortSignal
) {
    const response = record(
        await requestJson(
            base +
                '/list?' +
                new URLSearchParams({
                    query,
                    page: String(page),
                    pageSize: '20',
                }),
            undefined,
            { signal }
        )
    )
    return {
        items: list(response.items, summary),
        total: integer(response.total),
    }
}
export async function loadDetail(
    id: string,
    revision: number,
    signal: AbortSignal,
    withLogic = false
) {
    const endpoint = withLogic ? '/logic?revision=' : '/detail?revision='
    return detail(
        await requestJson(url(id) + endpoint + revision, undefined, {
            signal,
        })
    )
}
export async function update(id: string, body: Release) {
    return summary(
        await requestJson(url(id) + '/update', body, { timeoutMs: 90000 })
    )
}
export function deleteDataset(row: Summary) {
    return requestJson(url(row.id) + '/delete', {
        version: row.version,
    } satisfies Schemas['DatasetChangeVO'])
}
export async function loadRuns(id: string, signal: AbortSignal) {
    return list(
        await requestJson(url(id) + '/runs', undefined, { signal }),
        run
    )
}
export async function loadMappings(id: string, signal: AbortSignal) {
    return list(
        await requestJson(url(id) + '/mappings', undefined, { signal }),
        string
    )
}
export async function read(
    id: string,
    body: Query,
    download: boolean,
    signal: AbortSignal
) {
    return preview(
        await requestJson(url(id) + (download ? '/export' : '/preview'), body, {
            signal,
            timeoutMs: 100000,
        })
    )
}
export async function cancel(id: string, requestId: string) {
    return boolean(
        await requestJson(
            url(id) + '/cancel/' + encodeURIComponent(requestId),
            {}
        )
    )
}
