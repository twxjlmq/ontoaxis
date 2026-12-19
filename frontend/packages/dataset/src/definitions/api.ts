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
function parseDatasetRun(value: unknown): Schemas['DatasetRunVO'] {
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
    const responseData = await requestJson(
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
    const response = record(responseData)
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
    const response = await requestJson(
        url(id) + endpoint + revision,
        undefined,
        {
            signal,
        }
    )
    return detail(response)
}
export async function update(id: string, body: Release) {
    const response = await requestJson(url(id) + '/update', body, {
        timeoutMs: 90000,
    })
    return summary(response)
}
export function deleteDataset(row: Summary) {
    return requestJson(url(row.id) + '/delete', {
        version: row.version,
    } satisfies Schemas['DatasetChangeVO'])
}
export async function loadRuns(id: string, signal: AbortSignal) {
    const response = await requestJson(url(id) + '/runs', undefined, { signal })
    return list(response, parseDatasetRun)
}
export async function loadMappings(id: string, signal: AbortSignal) {
    const response = await requestJson(url(id) + '/mappings', undefined, {
        signal,
    })
    return list(response, string)
}
export async function read(
    id: string,
    body: Query,
    download: boolean,
    signal: AbortSignal
) {
    const response = await requestJson(
        url(id) + (download ? '/export' : '/preview'),
        body,
        {
            signal,
            timeoutMs: 100000,
        }
    )
    return preview(response)
}
export async function cancel(id: string, requestId: string) {
    const response = await requestJson(
        url(id) + '/cancel/' + encodeURIComponent(requestId),
        {}
    )
    return boolean(response)
}

export type Quality = Schemas['DatasetQualityVO']
export type QualityRule = Schemas['DatasetQualityRuleVO']
export type QualityReport = Schemas['DatasetQualityReportVO']
export const qualityStatuses = {
    PASSED: '通过',
    WARNING: '告警',
    FAILED: '失败',
}
function qualityData(value: unknown, revision: number): Quality {
    const data = record(value),
        r = record(data.rule)
    if (integer(r.revision) !== revision)
        throw new Error('Unexpected quality revision')
    return {
        rule: {
            revision,
            version: integer(r.version),
            minimumRows: integer(r.minimumRows),
            maximumRows: integer(r.maximumRows),
            changePercent: integer(r.changePercent),
        },
        reports: list(data.reports, (item): QualityReport => {
            const report = record(item),
                status = string(report.status)
            if (
                integer(report.revision) !== revision ||
                !Object.hasOwn(qualityStatuses, status)
            )
                throw new Error('Unexpected quality report')
            return {
                id: string(report.id),
                revision,
                ruleVersion: integer(report.ruleVersion),
                rowCount: integer(report.rowCount),
                status: status as keyof typeof qualityStatuses,
                reason: string(report.reason),
                startedAt: string(report.startedAt),
            }
        }),
    }
}
export async function loadQuality(
    id: string,
    revision: number,
    signal: AbortSignal
) {
    const data = await requestJson(
        url(id) + '/quality?revision=' + revision,
        undefined,
        { signal }
    )
    return qualityData(data, revision)
}
export async function saveQuality(id: string, body: QualityRule) {
    const response = await requestJson(url(id) + '/quality', body)
    return qualityData(response, body.revision)
}

export type FieldTrace = Schemas['DatasetFieldLineageVO']
export type FieldImpact = Schemas['ObjectFieldImpactVO']
export async function loadFieldTrace(
    id: string,
    revision: number,
    signal: AbortSignal
) {
    const data = await requestJson(
        url(id) + '/field-lineage?revision=' + revision,
        undefined,
        { signal }
    )
    return list(data, (value): FieldTrace => {
        const r = record(value)
        return {
            field: string(r.field),
            type: string(r.type),
            complete: boolean(r.complete),
            sources: list(r.sources, string),
            nodes: list(r.nodes, string),
        }
    })
}
export async function loadFieldImpact(
    id: string,
    revision: number,
    signal: AbortSignal
) {
    const query = new URLSearchParams({
        datasetId: id,
        revision: String(revision),
    })
    const data = await requestJson(
        '/api/object/type/field-impact?' + query,
        undefined,
        { signal }
    )
    return list(data, (value): FieldImpact => {
        const r = record(value)
        return {
            field: string(r.field),
            typeCode: string(r.typeCode),
            property: string(r.property),
            release: integer(r.release),
        }
    })
}
