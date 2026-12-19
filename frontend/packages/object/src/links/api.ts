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
type Schema = components['schemas']
export type LinkType = Schema['LinkTypeVO']
export type Link = Schema['LinkInstanceVO']
export type Run = Schema['LinkSyncRunVO']
export type RunRequest = Schema['LinkSyncRequestVO']
export type Projection = Schema['GraphProjectionVO']
export type PathResult = Schema['GraphResultVO']
export type GraphQuery = Schema['GraphQueryVO']
export const path = '/object/links'
const links = '/api/object/link'
const graph = '/api/object/graph'
const endpoint = (id: string) => links + '/' + encodeURIComponent(id)
export const cardinalities: Record<string, string> = {
    ONE_TO_ONE: '一对一',
    ONE_TO_MANY: '一对多',
    MANY_TO_ONE: '多对一',
    MANY_TO_MANY: '多对多',
}
function audit(value: unknown) {
    const result = parseRecordAudit(value)
    if (!result) throw new Error('Missing link audit')
    return result
}
function attributes(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([name, v]) => [name, string(v)])
    )
}
function parseType(value: unknown): LinkType {
    const r = record(value),
        d = record(r.definition)
    const { cardinality, mode } = d
    if (
        cardinality !== 'ONE_TO_ONE' &&
        cardinality !== 'ONE_TO_MANY' &&
        cardinality !== 'MANY_TO_ONE' &&
        cardinality !== 'MANY_TO_MANY'
    )
        throw new Error('Invalid cardinality')
    if (mode !== 'FOREIGN_KEY' && mode !== 'DATASET')
        throw new Error('Invalid mode')
    return {
        id: string(r.id),
        version: integer(r.version),
        audit: audit(r.audit),
        sourceTypeName: string(r.sourceTypeName),
        targetTypeName: string(r.targetTypeName),
        definition: {
            code: string(d.code),
            forwardName: string(d.forwardName),
            reverseName: string(d.reverseName),
            description: string(d.description),
            sourceTypeId: string(d.sourceTypeId),
            targetTypeId: string(d.targetTypeId),
            cardinality,
            mode,
            sourceField: string(d.sourceField),
            targetField: string(d.targetField),
            datasetId: string(d.datasetId),
            revision: integer(d.revision),
            attributes: attributes(d.attributes),
        },
    }
}
function parseInstance(value: unknown): Link {
    const r = record(value)
    return {
        id: string(r.id),
        typeId: string(r.typeId),
        sourceId: string(r.sourceId),
        targetId: string(r.targetId),
        sourceTypeId: string(r.sourceTypeId),
        targetTypeId: string(r.targetTypeId),
        sourceTitle: string(r.sourceTitle),
        targetTitle: string(r.targetTitle),
        forwardName: string(r.forwardName),
        reverseName: string(r.reverseName),
        version: integer(r.version),
        release: integer(r.release),
        runId: string(r.runId),
        properties: attributes(r.properties),
        validFrom: string(r.validFrom),
        validTo: nullableString(r.validTo ?? null),
        audit: audit(r.audit),
    }
}
function parseRun(value: unknown): Run {
    const r = record(value),
        status = string(r.status)
    if (status !== 'RUNNING' && status !== 'SUCCEEDED' && status !== 'FAILED')
        throw new Error('Invalid status')
    return {
        id: string(r.id),
        typeId: string(r.typeId),
        release: integer(r.release),
        status,
        preview: boolean(r.preview),
        cursorField: string(r.cursorField ?? ''),
        retryOf: string(r.retryOf ?? ''),
        cursorValue: string(r.cursorValue ?? ''),
        matched: integer(r.matched),
        created: integer(r.created),
        ended: integer(r.ended),
        issues: list(r.issues, string),
        startedAt: string(r.startedAt),
        finishedAt: nullableString(r.finishedAt ?? null),
        audit: audit(r.audit),
    }
}
async function paged<T>(
    url: string,
    page: number,
    signal: AbortSignal,
    params: Record<string, string>,
    parse: (value: unknown) => T
) {
    const q = new URLSearchParams({
        page: String(page),
        pageSize: '20',
        ...params,
    })
    const response = await requestJson(url + '?' + q, undefined, { signal })
    const r = record(response)
    return { items: list(r.items, parse), total: integer(r.total) }
}
export function fetchLinks(
    query: string,
    page: number,
    signal: AbortSignal,
    objectTypeId?: string,
    outgoingOnly = false
) {
    return paged(
        links + '/list',
        page,
        signal,
        {
            query,
            ...(objectTypeId ? { objectTypeId } : {}),
            ...(outgoingOnly ? { outgoingOnly: 'true' } : {}),
        },
        parseType
    )
}
export async function fetchLink(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(id) + '/detail?release=' + release,
        undefined,
        { signal }
    )
    return parseType(response)
}
export async function saveLink(id: string, body: Schema['LinkTypeWriteVO']) {
    const response = await requestJson(
        id ? endpoint(id) + '/update' : links + '/create',
        body
    )
    return parseType(response)
}
export function removeLink(type: LinkType) {
    return requestJson(endpoint(type.id) + '/delete', { version: type.version })
}
export function fetchInstances(
    criteria: { objectId?: string; typeId?: string; outgoingOnly?: 'true' },
    history: boolean,
    page: number,
    signal: AbortSignal
) {
    return paged(
        links + '/instances',
        page,
        signal,
        { ...criteria, history: String(history) },
        parseInstance
    )
}
export function unlink(instance: Link) {
    return requestJson(
        endpoint('instances') +
            '/' +
            encodeURIComponent(instance.id) +
            '/unlink',
        { version: instance.version }
    )
}
export function fetchRuns(id: string, page: number, signal: AbortSignal) {
    return paged(endpoint(id) + '/runs', page, signal, {}, parseRun)
}
export async function sync(typeId: string, request: RunRequest) {
    const response = await requestJson(endpoint(typeId) + '/sync', request, {
        timeoutMs: 240000,
    })
    return parseRun(response)
}

export async function projection(
    rebuild: boolean,
    signal?: AbortSignal
): Promise<Projection> {
    const response = await requestJson(
        graph + (rebuild ? '/rebuild' : '/status'),
        rebuild ? {} : undefined,
        { signal }
    )
    const r = record(response)
    const status = string(r.status)
    if (
        status !== 'DISABLED' &&
        status !== 'BUILDING' &&
        status !== 'READY' &&
        status !== 'LAGGING' &&
        status !== 'FAILED' &&
        status !== 'UNAVAILABLE'
    )
        throw new Error('Invalid projection status')
    return {
        enabled: boolean(r.enabled),
        status,
        pending: integer(r.pending),
        updatedAt: nullableString(r.updatedAt ?? null),
    }
}
export async function fetchPaths(
    query: GraphQuery,
    signal: AbortSignal
): Promise<PathResult> {
    const response = await requestJson(graph + '/paths', query, { signal })
    const r = record(response)
    const plan = string(r.plan)
    if (plan !== 'NEO4J' && plan !== 'POSTGRESQL')
        throw new Error('Invalid traversal plan')
    return {
        plan,
        total: integer(r.total),
        paths: list(r.paths, (v) => {
            const path = record(v)
            const nodes = list(path.nodes, (value) => {
                const n = record(value)
                return {
                    id: string(n.id),
                    typeId: string(n.typeId),
                    title: string(n.title),
                }
            })
            const edgeIds = list(path.edgeIds, string)
            if (
                nodes.length !== query.linkTypeIds.length + 1 ||
                edgeIds.length !== query.linkTypeIds.length ||
                nodes[0]?.id !== query.startId ||
                (query.targetId && nodes.at(-1)?.id !== query.targetId)
            )
                throw new Error('Invalid path')
            return { nodes, edgeIds }
        }),
    }
}
export type GraphView = Schema['GraphViewVO']
const views = graph + '/views'
function parseView(value: unknown): GraphView {
    const r = record(value)
    const view = {
        id: string(r.id),
        name: string(r.name),
        table: boolean(r.table),
        audit: audit(r.audit),
    }
    if (r.query == null) return { ...view, query: null }
    const q = record(r.query)
    const linkTypeIds = list(q.linkTypeIds, string),
        reverse = list(q.reverse, boolean)
    if (
        linkTypeIds.length < 1 ||
        linkTypeIds.length > 3 ||
        reverse.length !== linkTypeIds.length
    )
        throw new Error('Invalid path definition')
    return {
        ...view,
        query: {
            startId: string(q.startId),
            linkTypeIds,
            reverse,
            page: integer(q.page),
            pageSize: integer(q.pageSize),
            targetId: string(q.targetId ?? ''),
            search: string(q.search ?? ''),
        },
    }
}
export async function fetchViews(startId: string, signal: AbortSignal) {
    const response = await requestJson(
        views + '?startId=' + encodeURIComponent(startId),
        undefined,
        { signal }
    )
    return list(response, parseView)
}
export async function saveView(body: Schema['GraphViewSaveVO']) {
    return parseView(await requestJson(views + '/create', body))
}
export function deleteView(id: string) {
    return requestJson(views + '/' + encodeURIComponent(id) + '/delete', {})
}
