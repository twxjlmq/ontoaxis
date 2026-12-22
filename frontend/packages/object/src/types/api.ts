import type { components } from '@ontoaxis/contract/management'
import { types, sources, displays, statuses, visibilities } from './rules'
import {
    boolean,
    failureMessage,
    HttpError,
    integer,
    list,
    nullableString,
    record,
    parseRecordAudit,
    requestJson,
    string,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Summary = Schemas['ObjectTypeSummaryVO']
export type Definition = Schemas['ObjectTypeDefinitionVO']
export type Property = Schemas['ObjectPropertyVO']
export type Detail = Schemas['ObjectTypeDetailVO']
export type Preview = Schemas['ObjectMappingPreviewVO']
export type Write = Schemas['ObjectTypeWriteVO']

const base = '/api/object/type'
const datasets = '/api/dataset/definition'
export const path = '/object/types'
export const date = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
    timeZone: 'Asia/Shanghai',
})

export function message(error: unknown) {
    if (error instanceof HttpError) {
        if (error.status === 409)
            return '保存冲突：API 名称可能已存在，或类型、数据集及所依赖的管道已变化。请刷新后核对。'
        if (error.status === 422)
            return '定义、映射或数据来源未通过校验。请核对标识、类型、精度、字段来源及绑定的管道版本。'
        if (error.status === 404) return '未找到可访问的类型、数据集或版本。'
        if (error.status === 503) return '数据来源暂时不可用，请稍后重试。'
    }
    return failureMessage(error)
}

function choice<T extends string>(
    options: Record<T, string>,
    value: unknown
): T {
    if (typeof value !== 'string' || !Object.hasOwn(options, value))
        throw new Error('Invalid option')
    return value as T
}
function metadata(r: Record<string, unknown>) {
    return {
        status: choice(statuses, r.status),
        visibility: choice(visibilities, r.visibility),
        icon: string(r.icon),
        color: string(r.color),
    }
}
export function parseSummary(value: unknown): Summary {
    const r = record(value)
    return {
        id: string(r.id),
        name: string(r.name),
        code: string(r.code),
        description: string(r.description),
        owner: string(r.owner),
        version: integer(r.version),
        publishedVersion: integer(r.publishedVersion),
        syncing: boolean(r.syncing ?? false),
        ...metadata(r),
        audit: parseRecordAudit(r.audit),
    }
}
function parseProperty(value: unknown): Property {
    const p = record(value)
    return {
        name: string(p.name),
        code: string(p.code),
        description: string(p.description),
        type: choice(types, p.type),
        source: choice(sources, p.source),
        field: string(p.field),
        referenceTypeId: string(p.referenceTypeId),
        required: boolean(p.required),
        indexed: boolean(p.indexed),
        options: list(p.options, string),
        defaultValue: string(p.defaultValue),
        unit: string(p.unit),
        precision: integer(p.precision),
        scale: integer(p.scale),
        display: choice(displays, p.display),
    }
}
export function parseDefinition(value: unknown): Definition {
    const d = record(value)
    return {
        ...metadata(d),
        name: string(d.name),
        code: string(d.code),
        description: string(d.description),
        pluralName: string(d.pluralName),
        deprecationReason: string(d.deprecationReason),
        deprecationDate: string(d.deprecationDate),
        replacementId: string(d.replacementId),
        datasetId: string(d.datasetId),
        revision: integer(d.revision),
        identity: list(d.identity, string),
        titleProperty: string(d.titleProperty),
        properties: list(d.properties, parseProperty),
    }
}
function parseDetail(value: unknown): Detail {
    const r = record(value)
    return {
        summary: parseSummary(r.summary),
        release: integer(r.release),
        definition: parseDefinition(r.definition),
        versions: list(r.versions, (v) => {
            const item = record(v)
            return {
                release: integer(item.release),
                publishedAt: string(item.publishedAt),
                audit: parseRecordAudit(item.audit),
                datasetId: string(item.datasetId),
                revision: integer(item.revision),
            }
        }),
        references: list(r.references, string),
    }
}

async function pageOf<T>(
    endpoint: string,
    query: string,
    page: number,
    filters: Record<string, string>,
    signal: AbortSignal,
    parse: (v: unknown) => T
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '20',
        ...filters,
    })
    const response = await requestJson(
        endpoint + '/list?' + params,
        undefined,
        { signal }
    )
    const r = record(response)
    return { items: list(r.items, parse), total: integer(r.total) }
}
export function findTypes(
    query: string,
    page: number,
    signal: AbortSignal,
    status = '',
    visibility = ''
) {
    return pageOf(
        base,
        query,
        page,
        {
            ...(status ? { status } : {}),
            ...(visibility ? { visibility } : {}),
        },
        signal,
        parseSummary
    )
}

export function findDatasets(query: string, page: number, signal: AbortSignal) {
    return pageOf(datasets, query, page, {}, signal, (v) => {
        const r = record(v)
        return {
            id: string(r.id),
            name: string(r.name),
            revision: integer(r.currentVersion),
            description: string(r.description),
        }
    })
}
export async function fetchDataset(
    id: string,
    revision: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        datasets +
            '/' +
            encodeURIComponent(id) +
            '/detail?revision=' +
            revision,
        undefined,
        { signal }
    )
    const r = record(response)
    const outputs = list(record(r.plan).fields, (v) => {
        const item = record(v)
        return { name: string(item.name), type: string(item.type) }
    })
    const fields = list(r.fields, (v) => {
        const item = record(v)
        const name = string(item.name),
            output = outputs.find((f) => f.name === name)
        if (!output) throw new Error('Invalid output')
        return {
            name,
            type: output.type,
            meaning: string(item.meaning),
            unit: string(item.unit),
            required: boolean(item.required),
            unique: boolean(item.unique),
        }
    })
    return {
        id,
        name: string(r.name),
        revision: integer(r.revision),
        grain: string(r.grain),
        fields,
        versions: list(r.versions, (v) => integer(record(v).revision)),
    }
}
export type Dataset = Awaited<ReturnType<typeof fetchDataset>>
export type Field = Dataset['fields'][number]
const url = (id: string) => base + '/' + encodeURIComponent(id)
export async function fetchDetail(
    id: string,
    release: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        url(id) + '/detail?release=' + release,
        undefined,
        {
            signal,
        }
    )
    return parseDetail(response)
}
export async function saveType(id: string, body: Write, wasBound: boolean) {
    const endpoint =
        body.definition.datasetId || wasBound ? base : base + '/standalone'
    const response = await requestJson(
        endpoint + (id ? '/' + encodeURIComponent(id) + '/update' : '/create'),
        body,
        { timeoutMs: 110000 }
    )
    return parseDetail(response)
}
export function deleteType(row: Summary) {
    return requestJson(url(row.id) + '/delete', { version: row.version })
}
export async function previewMapping(
    body: Write,
    signal: AbortSignal
): Promise<Preview> {
    const response = await requestJson(
        base + (body.definition.datasetId ? '' : '/standalone') + '/preview',
        body,
        { signal, timeoutMs: 110000 }
    )
    const r = record(response)
    const fields = list(r.fields, string),
        rows = list(r.rows, (row) => list(row, nullableString))
    if (
        fields.length !== body.definition.properties.length ||
        fields.some((code, i) => code !== body.definition.properties[i].code) ||
        rows.some((row) => row.length !== fields.length)
    )
        throw new Error('Inconsistent mapping')
    return {
        fields,
        rows,
        issues: list(r.issues, string),
        readAt: string(r.readAt),
        truncated: boolean(r.truncated),
        schema: string(r.schema),
    }
}
