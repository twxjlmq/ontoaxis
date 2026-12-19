import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    HttpError,
    record,
    parseRecordAudit,
    list,
    string,
    integer,
    boolean,
    failureMessage,
} from '@ontoaxis/web'
import type { Source } from './api'

type Schemas = components['schemas']
export type Endpoint = Schemas['ApiEndpointVO']
export type EndpointPagination = Schemas['ApiEndpointPaginationVO']
export type EndpointResult = Schemas['ApiEndpointResultVO']
export type EndpointInput = Schemas['SaveApiEndpointVO']
export type EndpointAction =
    'preview' | 'sync' | 'snapshot' | 'switch' | 'delete'

function root(source: Source) {
    return (
        '/api/dataconnection/data-source/' +
        encodeURIComponent(source.id) +
        '/endpoints'
    )
}
function pairs(data: unknown): Record<string, string> {
    return Object.fromEntries(
        Object.entries(record(data)).map(([key, value]) => [key, string(value)])
    )
}
function parsePagination(value: unknown): EndpointPagination | undefined {
    if (value == null) return undefined
    const item = record(value)
    const mode = string(item.mode)
    if (mode !== 'PAGE' && mode !== 'OFFSET' && mode !== 'CURSOR')
        throw new Error('不支持的分页方式')
    return {
        mode,
        positionParam: string(item.positionParam),
        sizeParam: string(item.sizeParam),
        start: integer(item.start),
        pageSize: integer(item.pageSize),
        maxPages: integer(item.maxPages),
        nextCursorPath: string(item.nextCursorPath ?? ''),
        hasMorePath: string(item.hasMorePath ?? ''),
    }
}
function parseEndpoint(data: unknown): Endpoint {
    const row = record(data),
        rules = record(row.rules)
    return {
        id: string(row.id),
        name: string(row.name),
        path: string(row.path),
        method: string(row.method),
        enabled: boolean(row.enabled),
        version: integer(row.version),
        updater: string(row.updater),
        updatedAt: string(row.updatedAt),
        audit: parseRecordAudit(row.audit),
        ...summary(row),
        rules: {
            query: pairs(rules.query),
            pagination: parsePagination(rules.pagination),
            fields: pairs(rules.fields),
            body: string(rules.body),
            recordsPath: string(rules.recordsPath),
        },
    }
}
function summary(row: Record<string, unknown>) {
    return {
        recordCount: integer(row.recordCount),
        ...(row.syncedAt ? { syncedAt: string(row.syncedAt) } : {}),
    }
}

export async function fetchEndpoints(
    source: Source,
    query: string,
    page: number,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(
        root(source) + '/list?' + params,
        undefined,
        {
            signal,
        }
    )
    const result = record(response)
    return {
        items: list(result.items, parseEndpoint),
        total: integer(result.total),
    }
}
export async function saveEndpoint(
    source: Source,
    body: EndpointInput,
    row?: Endpoint
) {
    const suffix = row
        ? '/' + encodeURIComponent(row.id) + '/update'
        : '/create'
    await requestJson(root(source) + suffix, body)
}
export async function runEndpoint(
    source: Source,
    row: Endpoint,
    action: EndpointAction,
    confirmPost: boolean,
    signal: AbortSignal
): Promise<EndpointResult | undefined> {
    const body: Schemas['ApiEndpointActionVO'] = {
        sourceVersion: source.version,
        version: row.version,
        confirmPost,
    }
    const data = await requestJson(
        root(source) + '/' + encodeURIComponent(row.id) + '/' + action,
        action === 'snapshot' ? undefined : body,
        {
            signal,
            timeoutMs:
                action === 'sync' && row.rules.pagination ? 70000 : 50000,
        }
    )
    if (action === 'delete' || action === 'switch') return
    const result = record(data)
    return {
        responseJson: string(result.responseJson),
        recordsJson: string(result.recordsJson),
        ...summary(result),
    }
}
export function endpointError(reason: unknown) {
    if (reason instanceof HttpError) {
        switch (reason.status) {
            case 400:
                return '请检查接口配置、请求方法和确认信息。'
            case 404:
                return '接口或同步结果不存在，请刷新后重试。'
            case 409:
                return '名称重复，或数据源、接口已变化，请核对后刷新。'
            case 413:
                return '请检查页数上限和查询范围。单页最多 1,000 条、512 KiB，整批最多 10,000 条、4 MiB。'
            case 415:
                return '接口须返回 JSON 对象或数组。'
            case 422:
                return '请核对相对路径、查询参数、分页、JSON 和提取规则，参数及响应中不得包含凭据。'
            case 424:
                return '请核对授权、记录和字段路径。分页响应应返回数组，页内容或游标不能重复，并需正确提供结束标记。'
            case 504:
                return '分页采集超过 45 秒。请缩小查询范围或调整每页条数。'
            case 502:
                return '调用接口失败，请检查地址、请求参数与远端服务状态。'
        }
    }
    return failureMessage(reason)
}
