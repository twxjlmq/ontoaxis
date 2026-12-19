import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    requestStream,
    record,
    list,
    string,
    boolean,
    integer,
    parseRecordAudit,
} from '@ontoaxis/web'
import { url as logicEndpoint } from '../logic/api'
import { endpoint, reference } from './api'
import { conversation, type Conversation } from '../chat/api'
type Schema = components['schemas']
export type Trace = Schema['AgentTraceVO']
export type Span = Schema['AgentSpanVO']
export type Answer = Schema['AgentAnswerVO']
export type Request = Schema['AgentRunVO']
export type Run = Schema['AgentRunSummaryVO']
export type Handoff = {
    chat: Conversation
    question: string
    result: Answer
    titles: Record<string, string>
}
function fields(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([k, v]) => [k, string(v)])
    )
}
function step(value: unknown) {
    const r = record(value)
    return {
        kind: string(r.kind),
        name: string(r.name),
        elapsedMs: integer(r.elapsedMs),
        page: r.page == null ? 0 : integer(r.page),
    }
}
export async function runAgent(
    id: string,
    body: Request,
    signal: AbortSignal,
    onDelta?: (text: string) => void,
    asFunction = false
): Promise<Answer> {
    const opts = { signal, timeoutMs: 120000 }
    let response: unknown
    if (asFunction) {
        response = await requestJson(
            endpoint(id) + '/function/call',
            { ...body, keepHistory: false },
            opts
        )
    } else if (onDelta) {
        await requestStream(
            endpoint(id) + '/stream',
            body,
            (frame) => {
                const r = record(frame)
                if (response !== undefined || r.error !== undefined)
                    throw new Error('Invalid stream')
                if (r.result !== undefined) response = r.result
                else onDelta(string(r.delta))
            },
            opts
        )
    } else response = await requestJson(endpoint(id) + '/run', body, opts)
    const data = record(response)
    if (data.requestId !== body.requestId)
        throw new Error('Unexpected response')
    return {
        requestId: body.requestId,
        answer: string(data.answer),
        steps: list(data.steps, step),
        references: list(data.references, reference),
        objectCitations: list(data.objectCitations, (v) => {
            const row = record(v),
                kind = string(row.kind)
            if (kind !== 'OBJECT' && kind !== 'OBJECT_SET')
                throw new Error('Unknown source')
            return {
                kind,
                typeId: string(row.typeId),
                id: string(row.id),
                title: string(row.title),
                name: string(row.name),
                total: integer(row.total),
                targets: list(row.targets ?? [], string),
            }
        }),
        variables: fields(data.variables),
        objectSets: Object.fromEntries(
            Object.entries(record(data.objectSets ?? {})).map(([name, ids]) => [
                name,
                list(ids, string),
            ])
        ),
        actionId: string(data.actionId),
        actionVersion: integer(data.actionVersion),
        parameters: fields(data.parameters),
    }
}
export function feedback(id: string, requestId: string, helpful: boolean) {
    return requestJson(endpoint(id) + '/feedback', {
        requestId,
        helpful,
    } satisfies Schema['AgentFeedbackVO'])
}
export async function functionStatus(
    id: string,
    release: number,
    signal: AbortSignal,
    enabled?: boolean
): Promise<Schema['AgentFunctionVO']> {
    const url = endpoint(id) + '/function'
    const r = record(
        await (enabled === undefined
            ? requestJson(url + '?release=' + release, undefined, { signal })
            : requestJson(
                  url + '/configure',
                  {
                      release,
                      enabled,
                  } satisfies Schema['AgentFunctionConfigVO'],
                  { signal }
              ))
    )
    if (r.release !== release) throw new Error('Unexpected version')
    return {
        release,
        enabled: boolean(r.enabled),
        inputs: list(r.inputs, string),
    }
}
export async function transfer(id: string, requestId: string) {
    const response = await requestJson(endpoint(id) + '/handoff', {
        requestId,
    } satisfies Schema['AgentHandoffVO'])
    return conversation(response)
}
export async function metrics(
    id: string,
    signal: AbortSignal
): Promise<Schema['AgentMetricsVO']> {
    const response = await requestJson(endpoint(id) + '/metrics', undefined, {
        signal,
    })
    const r = record(response)
    return {
        sessions: integer(r.sessions),
        users: integer(r.users),
        positive: integer(r.positive),
        negative: integer(r.negative),
        runs: integer(r.runs),
        failed: integer(r.failed),
        elapsedMs: integer(r.elapsedMs),
        usage: list(r.usage, (v) => {
            const u = record(v)
            return { release: integer(u.release), runs: integer(u.runs) }
        }),
    }
}
export async function listRuns(id: string, page: number, signal: AbortSignal) {
    const response = await requestJson(
        endpoint(id) + '/runs?page=' + page + '&pageSize=20',
        undefined,
        { signal }
    )
    const res = record(response)
    return {
        total: integer(res.total),
        items: list(res.items, (v): Run => {
            const r = record(v),
                audit = parseRecordAudit(r.audit)
            if (!audit) throw new Error('Missing audit')
            return {
                requestId: string(r.requestId),
                release: integer(r.release),
                status: string(r.status),
                elapsedMs: integer(r.elapsedMs),
                steps: list(r.steps, step),
                helpful: r.helpful == null ? null : boolean(r.helpful),
                audit,
            }
        }),
    }
}

/** 仅在用户展开单个请求时按需加载，不将其他请求的详情合并到历史列表。 */
export async function getTrace(
    agentId: string,
    requestId: string,
    signal: AbortSignal,
    logic = false
): Promise<Trace> {
    const response = await requestJson(
        (logic ? logicEndpoint(agentId) : endpoint(agentId)) +
            '/runs/' +
            encodeURIComponent(requestId) +
            '/trace',
        undefined,
        { signal }
    )
    const data = record(response)
    if (data.requestId !== requestId) throw new Error('Unexpected trace')
    return {
        requestId,
        release: integer(data.release),
        status: string(data.status),
        elapsedMs: integer(data.elapsedMs),
        spans: list(data.spans, parseSpan),
    }
}

/** 目标和评估器的时间段使用同一份契约。 */
export function parseSpan(value: unknown): Span {
    const row = record(value)
    return {
        id: integer(row.id),
        parentId: integer(row.parentId),
        kind: string(row.kind),
        name: string(row.name),
        startMs: integer(row.startMs),
        elapsedMs: integer(row.elapsedMs),
        status: string(row.status),
        errorCode: string(row.errorCode),
        inputs: list(row.inputs, (item) => string(item)),
        output: string(row.output),
        page: integer(row.page),
        inputTokens: row.inputTokens == null ? null : integer(row.inputTokens),
        outputTokens:
            row.outputTokens == null ? null : integer(row.outputTokens),
    }
}
