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
import { parseSummary, parseDefinition } from '../types/api'

type Schemas = components['schemas']
export type ExplorerSchema = Schemas['ObjectExplorerSchemaVO']
export type Query = Schemas['ObjectQueryVO']
export type Filter = Query['filters'][number]
export type Instance = Schemas['ObjectInstanceVO']
export type ObjectView = Schemas['ObjectDetailVO']
const base = '/api/object/instance/'

// 面向浏览器和运行态只读调用方。保留旧绑定需要的当前版本，不提供管理历史。
export async function fetchSchema(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        base + encodeURIComponent(id) + '/schema?release=' + release,
        undefined,
        { signal }
    )
    const row = record(response)
    const schema = {
        summary: parseSummary(row.summary),
        definition: parseDefinition(row.definition),
        protectedType: boolean(row.protectedType),
        operations: list(row.operations, string),
        editable: list(row.editable, string),
        searchable: list(row.searchable, string),
        masked: list(row.masked, string),
    } satisfies Schemas['ObjectExplorerSchemaVO']
    return {
        ...schema,
        release: release || schema.summary.publishedVersion,
        references: [],
        versions: [],
    }
}

export async function fetchTypes(
    keyword: string,
    page: number,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        keyword,
        page: String(page),
        pageSize: '50',
    })
    const response = await requestJson(base + 'types?' + params, undefined, {
        signal,
    })
    const result = record(response)
    return {
        items: list(result.items, parseSummary),
        total: integer(result.total),
    }
}

function instance(value: unknown): Instance {
    const r = record(value)
    const audit = parseRecordAudit(r.audit)
    if (!audit) throw new Error('Missing object audit')
    const properties = Object.fromEntries(
        Object.entries(record(r.properties)).map(([k, v]) => [k, string(v)])
    )
    return {
        id: string(r.id),
        title: string(r.title),
        businessKey: string(r.businessKey),
        properties,
        release: integer(r.release),
        version: integer(r.version),
        runId: string(r.runId),
        deletionCandidate: boolean(r.deletionCandidate),
        audit,
    }
}

export async function queryObjects(
    typeId: string,
    query: Query,
    signal: AbortSignal
) {
    const response = await requestJson(
        base + encodeURIComponent(typeId) + '/query',
        query,
        {
            signal,
        }
    )
    const result = record(response)
    return { items: list(result.items, instance), total: integer(result.total) }
}
export async function aggregateObjects(
    typeId: string,
    request: Schemas['ObjectAggregateVO'],
    signal: AbortSignal
): Promise<Schemas['ObjectBucketVO'][]> {
    const result = await requestJson(
        base + encodeURIComponent(typeId) + '/aggregate',
        request,
        { signal }
    )
    return list(result, (item) => {
        const r = record(item)
        return {
            keys: list(r.keys, string),
            value: string(r.value),
            count: integer(r.count),
        }
    })
}

export async function fetchObject(
    typeId: string,
    id: string,
    signal: AbortSignal
): Promise<ObjectView> {
    const path =
        base +
        encodeURIComponent(typeId) +
        '/' +
        encodeURIComponent(id) +
        '/detail'
    const r = record(await requestJson(path, undefined, { signal }))
    return {
        instance: instance(r.instance),
        definition: parseDefinition(r.definition),
        datasetId: string(r.datasetId),
        revision: integer(r.revision),
        readId: string(r.readId),
        events: list(r.events, (v) => {
            const item = record(v)
            return {
                kind: string(item.kind),
                version: integer(item.version),
                runId: string(item.runId),
                createdAt: string(item.createdAt),
                creator: string(item.creator),
            }
        }),
    }
}
