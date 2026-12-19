import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Summary = Schema['AgentSummaryVO']
export type Definition = Schema['AgentDefinitionVO']
export type Detail = Schema['AgentDetailVO']
export type Variable = Schema['AgentVariableVO']
export type Tool = Schema['AgentToolVO']
export type Reference = Schema['ChatReferenceVO']
export const path = '/aip/agents'
const base = '/api/aip/agent'
export const endpoint = (id: string) => base + '/' + encodeURIComponent(id)
export const toolNames = {
    OBJECT: '对象查询',
    LINK: '关联计数',
    FUNCTION: '运行函数',
    CONTEXT_FUNCTION: '每轮检索函数',
    ACTION: '建议动作',
    CLARIFY: '向用户追问',
    STATE: '更新状态',
}
export function createDraft(): Definition {
    return {
        name: '',
        description: '',
        avatar: '🤖',
        instructions: '',
        placeholder: '',
        temperature: 0,
        providerId: '',
        providerVersion: 0,
        model: '',
        starters: [],
        references: [],
        variables: [],
        tools: [],
    }
}

function summary(value: unknown): Summary {
    const row = record(value)
    const audit = parseRecordAudit(row.audit)
    if (!audit) throw new Error('Missing audit')
    return {
        id: string(row.id),
        name: string(row.name),
        description: string(row.description),
        avatar: string(row.avatar),
        version: integer(row.version),
        release: integer(row.release),
        changed: boolean(row.changed),
        note: string(row.note),
        audit,
    }
}
export function reference(value: unknown): Reference {
    const row = record(value)
    return { id: string(row.id), release: integer(row.release) }
}
function tool(value: unknown): Tool {
    const row = record(value),
        kind = string(row.kind)
    if (!Object.hasOwn(toolNames, kind)) throw new Error('Unknown tool')
    return {
        kind: kind as keyof typeof toolNames,
        name: string(row.name),
        description: string(row.description),
        refId: string(row.refId),
        version: integer(row.version),
    }
}
function variable(value: unknown): Variable {
    const row = record(value),
        kind = string(row.kind)
    if (kind !== 'STRING' && kind !== 'OBJECT_SET')
        throw new Error('Unknown variable')
    return {
        kind,
        name: string(row.name),
        description: string(row.description),
        value: string(row.value),
        visible: boolean(row.visible),
        objectTypeId: string(row.objectTypeId),
        setId: string(row.setId),
        setVersion: integer(row.setVersion),
        outputFrom: string(row.outputFrom ?? ''),
        citationFrom: string(row.citationFrom ?? ''),
    }
}
function detail(value: unknown): Detail {
    const data = record(value),
        r = record(data.definition)
    if (typeof r.temperature !== 'number' || !Number.isFinite(r.temperature))
        throw new Error('Invalid temperature')
    return {
        summary: summary(data.summary),
        definition: {
            name: string(r.name),
            description: string(r.description),
            avatar: string(r.avatar),
            instructions: string(r.instructions),
            placeholder: string(r.placeholder),
            temperature: r.temperature,
            providerId: string(r.providerId),
            providerVersion: integer(r.providerVersion),
            model: string(r.model),
            starters: list(r.starters, string),
            references: list(r.references, reference),
            variables: list(r.variables, variable),
            tools: list(r.tools, tool),
        },
    }
}
export async function listAgents(
    q: string,
    recent: boolean,
    page: number,
    signal: AbortSignal,
    id = '',
    published = false
) {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (!id) {
        params.set('q', q)
        params.set('recent', String(recent))
        if (published) params.set('published', 'true')
    }
    const route = id ? endpoint(id) + '/versions' : base + '/list'
    const response = await requestJson(route + '?' + params, undefined, {
        signal,
    })
    const res = record(response)
    return { items: list(res.items, summary), total: integer(res.total) }
}
export async function readAgent(
    id: string,
    signal: AbortSignal,
    version = 0,
    release = 0
) {
    const params = new URLSearchParams({
        version: String(version),
        release: String(release),
    })
    const response = await requestJson(
        endpoint(id) + '/detail?' + params,
        undefined,
        {
            signal,
        }
    )
    return detail(response)
}
export function markOpened(id: string) {
    return requestJson(endpoint(id) + '/open', {})
}
export async function readPublished(
    id: string,
    release: number,
    signal: AbortSignal
) {
    if (!id || !Number.isSafeInteger(release) || release < 1)
        throw new Error('Invalid release')
    const detail = await readAgent(id, signal, 0, release)
    if (
        detail.summary.id !== id ||
        detail.summary.version !== release ||
        detail.summary.release !== release
    )
        throw new Error('Invalid version')
    return detail.definition
}
export async function studioInputs(id: string, release: number) {
    const definition = await readPublished(
        id,
        release,
        new AbortController().signal
    )
    return {
        strings: definition.variables
            .filter((v) => v.visible && v.kind === 'STRING')
            .map((v) => v.name),
        sets: definition.variables
            .filter(
                (v) =>
                    v.kind === 'OBJECT_SET' && (v.outputFrom || v.citationFrom)
            )
            .map((v) => ({ name: v.name, typeId: v.objectTypeId })),
    }
}
export async function studioAgents(keyword: string) {
    const { items } = await listAgents(
        keyword.trim(),
        false,
        1,
        new AbortController().signal,
        '',
        true
    )
    return items
        .filter((r) => r.release > 0)
        .map(({ id, name, release }) => ({ id, name, release }))
}
export async function readSource(r: Reference, signal: AbortSignal) {
    const response = await requestJson(
        '/api/wiki/article/' +
            encodeURIComponent(r.id) +
            '/detail?release=' +
            r.release,
        undefined,
        { signal }
    )
    const detail = record(response)
    return string(record(detail.summary).title)
}
export async function saveAgent(
    definition: Definition,
    note: string,
    row?: Summary
) {
    const response = await requestJson(
        row ? endpoint(row.id) + '/update' : base + '/create',
        {
            definition,
            version: row?.version ?? 0,
            note,
        } satisfies Schema['AgentSaveVO']
    )
    return detail(response)
}
export async function publishAgent(row: Summary) {
    const response = await requestJson(endpoint(row.id) + '/publish', {
        version: row.version,
    } satisfies Schema['ChatVersionVO'])
    return detail(response)
}
export function removeAgent(row: Summary) {
    return requestJson(endpoint(row.id) + '/delete', {
        version: row.version,
    } satisfies Schema['ChatVersionVO'])
}
