import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    record,
    string,
    requestJson,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Run = Schema['ObservedRunVO']
export type Observation = Schema['ObservationVO']
export type Bucket = Schema['UsageBucketVO']
export type Scope = { kind?: string; resourceId?: string; model?: string }

function usage(row: Record<string, unknown>) {
    return {
        calls: integer(row.calls),
        reported: integer(row.reported),
        tokens: integer(row.tokens),
    }
}
function bucket(value: unknown): Bucket {
    const row = record(value)
    return {
        bucket: string(row.bucket),
        executions: integer(row.executions),
        failures: integer(row.failures),
        p95Ms: integer(row.p95Ms),
        ...usage(row),
    }
}
function entry(value: unknown): Run {
    const row = record(value)
    return {
        kind: string(row.kind),
        resourceId: string(row.resourceId),
        name: string(row.name),
        release: integer(row.release),
        requestId: string(row.requestId),
        startedAt: string(row.startedAt),
        status: string(row.status),
        elapsedMs: integer(row.elapsedMs),
        errorCode: string(row.errorCode),
        ...usage(row),
    }
}
export async function executions(
    params: Scope & {
        status?: string
        days?: string
        keyword?: string
        release?: string
        minMs?: string
        maxMs?: string
    },
    page: number,
    signal: AbortSignal,
    limit = 20
): Promise<Observation> {
    const query = new URLSearchParams({
        page: String(page),
        pageSize: String(limit),
    })
    for (const [key, value] of Object.entries(params))
        if (value) query.set(key, value)
    const response = await requestJson(
        '/api/aip/observability/executions?' + query.toString(),
        undefined,
        { signal }
    )
    const data = record(response)
    return {
        items: list(data.items, entry),
        daily: list(data.daily, bucket),
        summary: bucket(data.summary),
    }
}

/** 仅在选择模型用量图例时加载，按实际执行资源汇总。 */
export async function loadLineageUsage(signal: AbortSignal) {
    const response = await requestJson(
        '/api/aip/observability/executions?days=7&pageSize=1&includeResources=true',
        undefined,
        { signal }
    )
    const data = record(response)
    return list(data.resources, (v) => {
        const row = record(v)
        return {
            kind: string(row.kind),
            resourceId: string(row.resourceId),
            ...usage(row),
        }
    })
}

export function tokens(row: Pick<Run, 'reported' | 'calls' | 'tokens'>) {
    const count = row.tokens.toLocaleString()
    if (!row.calls) return '—'
    if (row.reported === row.calls) return count
    return row.tokens || row.reported ? count + '（部分）' : '未上报'
}

export type ExecutionSpan = Schema['ExecutionSpanVO']
export type ExecutionChain = Schema['ExecutionChainVO']
export type ExecutionTrace = Schema['ExecutionTraceVO']
export type ExecutionPage = Schema['ExecutionPageVO']
export type TraceTarget =
    string | Pick<Run, 'kind' | 'resourceId' | 'requestId'>

function span(value: unknown): ExecutionSpan {
    const s = record(value)
    const startedAt = string(s.startedAt)
    const id = string(s.id)
    const elapsedMs = integer(s.elapsedMs)
    if (!id || !Number.isFinite(Date.parse(startedAt)) || elapsedMs < 0)
        throw new Error('Invalid span')
    return {
        id,
        parentId: string(s.parentId),
        kind: string(s.kind),
        resourceId: string(s.resourceId),
        name: string(s.name),
        release: integer(s.release),
        requestId: string(s.requestId),
        startedAt,
        elapsedMs,
        status: string(s.status),
        errorCode: string(s.errorCode),
    }
}
function chain(value: unknown): ExecutionChain {
    const s = record(value)
    const startedAt = string(s.startedAt)
    if (!Number.isFinite(Date.parse(startedAt)) || !validTraceId(s.traceId))
        throw new Error('Invalid chain')
    return {
        traceId: s.traceId,
        startedAt,
        elapsedMs: integer(s.elapsedMs),
        status: string(s.status),
        spanCount: integer(s.spanCount),
        failures: integer(s.failures),
        root: span(s.root),
    }
}
export function validTraceId(value: unknown): value is string {
    return (
        typeof value === 'string' &&
        /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i.test(value)
    )
}
const traces = '/api/aip/observability/traces'
export async function fetchExecutionChains(
    params: Record<string, string>,
    page: number,
    signal: AbortSignal
): Promise<ExecutionPage> {
    const q = new URLSearchParams({
        ...params,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(traces + '?' + q.toString(), undefined, {
        signal,
    })
    const data = record(response)
    return { total: integer(data.total), items: list(data.items, chain) }
}
export async function fetchExecutionTrace(
    target: TraceTarget,
    signal: AbortSignal
): Promise<ExecutionTrace> {
    if (typeof target === 'string' && !validTraceId(target))
        throw new Error('Invalid trace')
    const path =
        typeof target === 'string'
            ? encodeURIComponent(target)
            : 'lookup?' +
              new URLSearchParams({
                  kind: target.kind,
                  resourceId: target.resourceId,
                  requestId: target.requestId,
              }).toString()
    const response = await requestJson(traces + '/' + path, undefined, {
        signal,
    })
    const data = record(response)
    const traceId = string(data.traceId)
    const spans = list(data.spans, span)
    if (
        !validTraceId(traceId) ||
        (typeof target === 'string' && traceId !== target) ||
        new Set(spans.map((s) => s.id)).size !== spans.length
    )
        throw new Error('Invalid trace')
    return { traceId, spans, truncated: boolean(data.truncated) }
}

export type ExecutionLog = Schema['ExecutionLogVO']
export type ExecutionLogs = Schema['ExecutionLogsVO']
export type ExecutionModel = Schema['ExecutionModelVO']
export type ExecutionError = Schema['ExecutionErrorVO']

function event(value: unknown): ExecutionLog {
    const row = record(value)
    const at = string(row.at)
    if (!validTraceId(row.traceId) || !Number.isFinite(Date.parse(at)))
        throw new Error('Invalid execution event')
    return {
        at,
        traceId: row.traceId,
        span: span(row.span),
        level: string(row.level),
        event: string(row.event),
    }
}

function errorGroup(value: unknown): ExecutionError {
    const row = record(value)
    const lastAt = string(row.lastAt)
    if (!validTraceId(row.traceId) || !Number.isFinite(Date.parse(lastAt)))
        throw new Error('Invalid execution error')
    return {
        lastAt,
        traceId: row.traceId,
        kind: string(row.kind),
        code: string(row.code),
        count: integer(row.count),
    }
}

function modelUsage(value: unknown): ExecutionModel {
    const row = record(value)
    return {
        model: string(row.model),
        calls: integer(row.calls),
        reported: integer(row.reported),
        inputTokens: integer(row.inputTokens),
        outputTokens: integer(row.outputTokens),
    }
}

export async function fetchExecutionLogs(
    params: Record<string, string>,
    page: number,
    signal: AbortSignal
): Promise<ExecutionLogs> {
    const q = new URLSearchParams({
        ...params,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(
        '/api/aip/observability/logs?' + q.toString(),
        undefined,
        { signal }
    )
    const data = record(response)
    return {
        total: integer(data.total),
        items: list(data.items, event),
        errors: list(data.errors, errorGroup),
        models: list(data.models, modelUsage),
    }
}
