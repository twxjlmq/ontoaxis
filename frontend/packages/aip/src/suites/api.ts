import type { components } from '@ontoaxis/contract/management'
import {
    list,
    string,
    integer,
    record,
    boolean,
    parseRecordAudit,
    requestJson,
} from '@ontoaxis/web'
import { matchModes, outcomes, readGrader } from '../studio/eval-api'
import { parseSpan } from '../studio/run-api'
type Schema = components['schemas']
export type Suite = Schema['EvalSuiteVO']
export type Draft = Pick<Suite, 'id' | 'version' | 'definition'>
export type Summary = Schema['EvalSuiteSummaryVO']
export type Definition = Suite['definition']
export type Target = Definition['targets'][number]
export type Metric = Definition['metrics'][number]
export type TestCase = Definition['cases'][number]
export type Scenario = NonNullable<TestCase['scenario']>
export type Edit = Scenario['setup'][number]
export type Execution = Schema['EvalSuiteExecutionVO']
export type Result = Execution['results'][number]
export type Request = Schema['EvalSuiteRunVO']

const base = '/api/aip/evals/suites'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)
const fields = (value: unknown) =>
    Object.fromEntries(
        Object.entries(record(value)).map(([k, v]) => [k, string(v)])
    )
function numberValue(value: unknown) {
    if (value == null) return
    if (typeof value !== 'number' || !Number.isFinite(value))
        throw new Error('Invalid score')
    return value
}
function target(value: unknown): Target {
    const r = record(value),
        kind = string(r.kind)
    if (kind !== 'AGENT' && kind !== 'LOGIC') throw new Error('Unknown target')
    return {
        kind,
        name: string(r.name),
        resourceId: string(r.resourceId),
        release: integer(r.release),
        bindings: fields(r.bindings),
    }
}
export function metric(value: unknown): Metric {
    const r = record(value),
        matchMode = string(r.matchMode)
    if (!Object.hasOwn(matchModes, matchMode) || matchMode === 'NONE')
        throw new Error('Unknown metric')
    return {
        name: string(r.name),
        block: string(r.block ?? ''),
        matchMode,
        expectedColumn: string(r.expectedColumn ?? ''),
        ignoreCase: boolean(r.ignoreCase ?? false),
        ignoreWhitespace: boolean(r.ignoreWhitespace ?? false),
        threshold: numberValue(r.threshold),
        grader: readGrader(r.grader),
        targets: list(r.targets ?? [], integer),
        goal: boolean(r.goal ?? true),
    }
}
function edit(value: unknown): Edit {
    const r = record(value),
        operation = string(r.operation)
    if (!['CREATE', 'EDIT', 'DELETE', 'LINK', 'UNLINK'].includes(operation))
        throw new Error('Unknown edit')
    return {
        operation,
        object: string(r.object),
        properties: fields(r.properties),
    }
}
function preparation(value: unknown): NonNullable<Scenario['preparation']> {
    const r = record(value)
    return {
        resourceId: string(r.resourceId),
        release: integer(r.release),
        bindings: fields(r.bindings),
    }
}
export function testCase(value: unknown): TestCase {
    const r = record(value),
        s = r.scenario == null ? undefined : record(r.scenario)
    if (s?.mode != null && s.mode !== 'ONTOLOGY' && s.mode !== 'SYNTHETIC')
        throw new Error('Unknown simulation mode')
    return {
        name: string(r.name),
        values: fields(r.values),
        scenario: s
            ? {
                  ...(s.mode === 'ONTOLOGY' ? { mode: 'ONTOLOGY' } : {}),
                  ...(s.preparation == null
                      ? {}
                      : { preparation: preparation(s.preparation) }),
                  setup: list(s.setup, edit),
                  inputs: fields(s.inputs),
                  expected: list(s.expected, edit),
              }
            : undefined,
    }
}
function audit(value: unknown) {
    const a = parseRecordAudit(value)
    if (!a) throw new Error('Missing audit')
    return a
}
function suite(value: unknown): Suite {
    const r = record(value),
        d = record(r.definition)
    return {
        id: string(r.id),
        audit: audit(r.audit),
        version: integer(r.version),
        definition: {
            name: string(d.name),
            columns: list(d.columns ?? [], string),
            targets: list(d.targets, target),
            cases: list(d.cases, testCase),
            metrics: list(d.metrics, metric),
        },
    }
}
function status(value: unknown) {
    const key = string(value)
    if (!Object.hasOwn(outcomes, key)) throw new Error('Unknown result')
    return key as keyof typeof outcomes
}
function result(value: unknown): Result {
    const r = record(value)
    return {
        target: target(r.target),
        status: status(r.status),
        caseNumber: integer(r.caseNumber),
        iteration: integer(r.iteration),
        elapsedMs: integer(r.elapsedMs),
        modelCalls: integer(r.modelCalls),
        requestId: string(r.requestId ?? ''),
        preparationId: string(r.preparationId ?? ''),
        preparationRequestId: string(r.preparationRequestId ?? ''),
        errorCode: string(r.errorCode ?? ''),
        metrics: list(r.metrics, (v) => {
            const m = record(v),
                span =
                    m.graderSpan == null ? undefined : parseSpan(m.graderSpan)
            return {
                name: string(m.name),
                status: status(m.status),
                score: numberValue(m.score),
                errorCode: string(m.errorCode ?? ''),
                graderSpan: span && {
                    ...span,
                    inputTokens: span.inputTokens ?? undefined,
                    outputTokens: span.outputTokens ?? undefined,
                },
            }
        }),
        changes: list(r.changes ?? [], (v) => {
            const c = record(v)
            return {
                operation: string(c.operation),
                object: string(c.object),
                properties: list(c.properties, string),
            }
        }),
    }
}
function execution(value: unknown): Execution {
    const r = record(value)
    return {
        id: string(r.id),
        audit: audit(r.audit),
        version: integer(r.version),
        startedAt: string(r.startedAt),
        results: list(r.results, result),
    }
}
export async function listSuites(
    keyword: string,
    page: number,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        keyword,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(base + '/list?' + params, undefined, {
        signal,
    })
    const r = record(response)
    return {
        total: integer(r.total),
        items: list(r.items, (v): Summary => {
            const s = record(v)
            return {
                id: string(s.id),
                audit: audit(s.audit),
                version: integer(s.version),
                name: string(s.name),
                targetCount: integer(s.targetCount),
                caseCount: integer(s.caseCount),
                metricCount: integer(s.metricCount),
                updatedAt: string(s.updatedAt),
            }
        }),
    }
}
export async function loadSuite(id: string, signal: AbortSignal) {
    return suite(await requestJson(endpoint(id), undefined, { signal }))
}
export async function saveSuite(id: string, body: Schema['EvalSuiteSaveVO']) {
    const response = await requestJson(
        id ? endpoint(id) + '/update' : base + '/create',
        body
    )
    return suite(response)
}
export async function deleteSuite(id: string, version: number) {
    if (!boolean(await requestJson(endpoint(id) + '/delete', { version })))
        throw new Error('Delete failed')
}
export async function runSuite(id: string, body: Request) {
    const response = await requestJson(endpoint(id) + '/run', body, {
        timeoutMs: 300000,
    })
    return execution(response)
}
export async function listRuns(
    id: string,
    page: number,
    signal: AbortSignal,
    runId = ''
) {
    const response = await requestJson(
        endpoint(id) +
            '/runs?page=' +
            page +
            '&pageSize=20' +
            (runId ? '&runId=' + encodeURIComponent(runId) : ''),
        undefined,
        { signal }
    )
    const r = record(response)
    return { total: integer(r.total), items: list(r.items, execution) }
}
