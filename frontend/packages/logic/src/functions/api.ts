import type { components } from '@ontoaxis/contract/management'
import { types, operators } from './operators'
import {
    requestJson,
    list,
    integer,
    string,
    record,
    boolean,
    parseRecordAudit,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Summary = Schema['LogicSummaryVO']
export type Definition = Schema['LogicDefinitionVO']
export type Block = Schema['LogicBlockVO']
export type Argument = Schema['LogicArgumentVO']
export type Result = Schema['LogicResultVO']
export type Run = Schema['LogicRunVO']
export type Detail = Schema['LogicDetailVO']

export const path = '/logic/functions'
const base = '/api/logic/function'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)

function audit(value: unknown) {
    const parsed = parseRecordAudit(value)
    if (!parsed) throw new Error('Missing audit')
    return parsed
}

function summary(value: unknown): Summary {
    const r = record(value)
    return {
        id: string(r.id),
        code: string(r.code),
        name: string(r.name),
        description: string(r.description),
        owner: string(r.owner),
        version: integer(r.version),
        release: integer(r.release),
        changed: boolean(r.changed),
        audit: audit(r.audit),
    }
}

function parseOption<T extends string>(
    value: unknown,
    options: Record<T, string>
): T {
    const key = string(value)
    if (!Object.hasOwn(options, key)) throw new Error('Invalid Logic option')
    return key as T
}
const kinds = { ...types, REF: '引用' }
function detail(value: unknown): Detail {
    const r = record(value),
        d = record(r.definition)
    return {
        summary: summary(r.summary),
        definition: {
            code: string(d.code),
            name: string(d.name),
            description: string(d.description),
            inputs: list(d.inputs, (v) => {
                const p = record(v)
                return {
                    name: string(p.name),
                    type: parseOption<Definition['outputType']>(p.type, types),
                    description: string(p.description),
                }
            }),
            blocks: list(d.blocks, (v) => {
                const p = record(v)
                return {
                    name: string(p.name),
                    operator: parseOption<Block['operator']>(
                        p.operator,
                        operators
                    ),
                    arguments: list(p.arguments, (item) => {
                        const arg = record(item)
                        return {
                            kind: parseOption<Argument['kind']>(
                                arg.kind,
                                kinds
                            ),
                            value: string(arg.value),
                        }
                    }),
                }
            }),
            outputType: parseOption<Definition['outputType']>(
                d.outputType,
                types
            ),
            tests: list(d.tests, (v) => {
                const p = record(v)
                return {
                    name: string(p.name),
                    expected: string(p.expected),
                    inputs: Object.fromEntries(
                        Object.entries(record(p.inputs)).map(([k, w]) => [
                            k,
                            string(w),
                        ])
                    ),
                }
            }),
        },
    }
}

function run(value: unknown): Run {
    const r = record(value)
    return {
        id: string(r.id),
        functionId: string(r.functionId),
        version: integer(r.version),
        release: integer(r.release),
        mode: string(r.mode),
        caller: string(r.caller),
        status: string(r.status),
        message: string(r.message),
        elapsedUs: integer(r.elapsedUs),
        audit: audit(r.audit),
    }
}

function result(value: unknown): Result {
    const r = record(value)
    return {
        run: run(r.run),
        value: string(r.value),
        steps: list(r.steps, (v) => {
            const p = record(v)
            return {
                name: string(p.name),
                type: parseOption<Definition['outputType']>(p.type, types),
                value: string(p.value),
                elapsedUs: integer(p.elapsedUs),
            }
        }),
        assertions: list(r.assertions, (v) => {
            const p = record(v)
            return {
                name: string(p.name),
                passed: boolean(p.passed),
                actual: string(p.actual),
                message: string(p.message),
            }
        }),
    }
}

async function fetchPage<T>(
    url: string,
    page: number,
    signal: AbortSignal,
    parse: (v: unknown) => T,
    query?: string
) {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (query) params.set('query', query)
    const r = record(
        await requestJson(url + '?' + params, undefined, { signal })
    )
    return { items: list(r.items, parse), total: integer(r.total) }
}

export function fetchFunctions(
    query: string,
    page: number,
    signal: AbortSignal
) {
    return fetchPage(base + '/list', page, signal, summary, query)
}
export function fetchRuns(id: string, page: number, signal: AbortSignal) {
    return fetchPage(endpoint(id) + '/runs', page, signal, run)
}
export async function fetchFunction(
    id: string,
    release: number,
    signal: AbortSignal
) {
    return detail(
        await requestJson(
            endpoint(id) + '/detail?release=' + release,
            undefined,
            { signal }
        )
    )
}
export async function saveFunction(definition: Definition, current?: Summary) {
    return detail(
        await requestJson(
            current ? endpoint(current.id) + '/update' : base + '/create',
            {
                version: current?.version ?? 0,
                definition,
            } satisfies Schema['LogicWriteVO']
        )
    )
}
export async function publishFunction(current: Summary) {
    return detail(
        await requestJson(endpoint(current.id) + '/publish', {
            version: current.version,
        } satisfies Schema['LogicVersionVO'])
    )
}
export function deleteFunction(current: Summary) {
    return requestJson(endpoint(current.id) + '/delete', {
        version: current.version,
    } satisfies Schema['LogicVersionVO'])
}

export async function evaluate(
    current: Summary,
    definition: Definition,
    inputs: Record<string, string>,
    mode: 'preview' | 'test' | 'execute',
    release: number
) {
    const version = current.version
    const body =
        mode === 'execute'
            ? ({ release, inputs } satisfies Schema['LogicExecuteVO'])
            : mode === 'test'
              ? ({ version, definition } satisfies Schema['LogicTestRequestVO'])
              : ({
                    version,
                    definition,
                    inputs,
                } satisfies Schema['LogicPreviewVO'])
    return result(await requestJson(endpoint(current.id) + '/' + mode, body))
}
