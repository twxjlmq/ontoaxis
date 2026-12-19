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
import type { Filter, Query } from '../explorer/api'
type Schema = components['schemas']
export type SetSummary = Schema['ObjectSetSummaryVO']
export type SavedSet = Schema['SavedObjectSetVO']
export type WriteSet = Schema['SaveObjectSetVO']
export const kinds = { DYNAMIC: '动态集合', STATIC: '静态集合' }
const base = '/api/object/set'
export const explorerPath = '/object/explorer'
const endpoint = (id: string) => base + '/' + encodeURIComponent(id)
export function emptyQuery(): Query {
    return {
        search: '',
        filters: [],
        sort: '',
        descending: true,
        page: 1,
        pageSize: 20,
    }
}
function summary(value: unknown): SetSummary {
    const row = record(value),
        kind = string(row.kind),
        audit = parseRecordAudit(row.audit)
    if (!audit || (kind !== 'DYNAMIC' && kind !== 'STATIC'))
        throw new Error('Invalid object set')
    return {
        id: string(row.id),
        typeId: string(row.typeId),
        name: string(row.name),
        description: string(row.description),
        kind,
        version: integer(row.version),
        audit,
    }
}
function filter(value: unknown): Filter {
    const row = record(value)
    return {
        property: string(row.property),
        operator: string(row.operator),
        value: string(row.value),
        values: row.values == null ? undefined : list(row.values, string),
    }
}
function parseQuery(value: unknown): Query {
    const row = record(value)
    return {
        search: string(row.search),
        filters: list(row.filters, filter),
        sort: string(row.sort),
        descending: boolean(row.descending),
        page: integer(row.page),
        pageSize: integer(row.pageSize),
        keyword: row.keyword == null ? undefined : string(row.keyword),
        expression:
            row.expression == null
                ? undefined
                : list(row.expression, (item) => {
                      const step = record(item),
                          operator = string(step.operator)
                      if (
                          operator !== 'MATCH' &&
                          operator !== 'UNION' &&
                          operator !== 'SUBTRACT' &&
                          operator !== 'INTERSECT'
                      )
                          throw new Error('Invalid set operator')
                      return {
                          operator,
                          search: string(step.search),
                          filters: list(step.filters, filter),
                          ids:
                              step.ids == null
                                  ? undefined
                                  : list(step.ids, string),
                      }
                  }),
    }
}
function detail(value: unknown): SavedSet {
    const row = record(value),
        info = summary(row.summary),
        query = parseQuery(row.query),
        ids = list(row.ids, string)
    // 静态集合缺失成员约束时必须停止，不允许扩大为全量查询。
    if (info.kind === 'STATIC') {
        const step = query.expression?.[0]
        if (
            !step?.ids ||
            step.operator !== 'MATCH' ||
            query.expression?.length !== 1 ||
            ids.length !== step.ids.length ||
            !ids.every((id) => step.ids?.includes(id))
        )
            throw new Error('Invalid static set')
    }
    return { summary: info, query, ids }
}
export async function listSets(
    typeId: string,
    q: string,
    page: number,
    signal: AbortSignal,
    historyId?: string
) {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (!historyId) {
        params.set('typeId', typeId)
        params.set('q', q)
    }
    const path = historyId ? endpoint(historyId) + '/history' : base + '/list'
    const response = await requestJson(path + '?' + params, undefined, {
        signal,
    })
    const data = record(response)
    return { items: list(data.items, summary), total: integer(data.total) }
}
export async function readSet(
    id: string,
    version: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(id) + '/detail?version=' + version,
        undefined,
        { signal }
    )
    const data = detail(response)
    if (data.summary.id !== id || data.summary.version !== version)
        throw new Error('Object set version not available')
    return data
}
export async function saveSet(id: string, body: WriteSet) {
    const response = await requestJson(
        id ? endpoint(id) + '/update' : base + '/create',
        body
    )
    return detail(response)
}
export function deleteSet(row: SetSummary) {
    return requestJson(endpoint(row.id) + '/delete', { version: row.version })
}
