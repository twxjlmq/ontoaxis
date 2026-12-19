import type { components } from '@ontoaxis/contract/management'
import {
    HttpError,
    failureMessage,
    integer,
    list,
    record,
    parseRecordAudit,
    requestJson,
    string,
} from '@ontoaxis/web'
import type { Source } from '../api'
import type { Endpoint } from '../endpoint-api'
import { parseContent } from '../online-document/api'

type Schemas = components['schemas']
export type SourceVersion = Schemas['SourceVersionVO']
export type VersionTarget = { source: Source; endpoint?: Endpoint }

function root(target: VersionTarget) {
    return (
        '/api/dataconnection/data-source/' +
        encodeURIComponent(target.source.id) +
        '/versions'
    )
}
function params({ source, endpoint }: VersionTarget) {
    const query = new URLSearchParams({ sourceVersion: String(source.version) })
    if (endpoint) {
        query.set('endpointId', endpoint.id)
        query.set('endpointVersion', String(endpoint.version))
    }
    return query
}
function parseVersion(value: unknown): SourceVersion {
    const row = record(value)
    return {
        id: string(row.id),
        number: integer(row.number),
        contentType: string(row.contentType),
        size: integer(row.size),
        recordCount: integer(row.recordCount),
        sha256: string(row.sha256),
        createdAt: string(row.createdAt),
        actor: string(row.actor),
        audit: parseRecordAudit(row.audit),
        restoredFrom: integer(row.restoredFrom),
    }
}
export const versionPageSize = 6
export async function listVersions(
    target: VersionTarget,
    page: number,
    signal: AbortSignal
) {
    const query = params(target)
    query.set('page', String(page))
    query.set('pageSize', String(versionPageSize))
    const response = await requestJson(
        root(target) + '/list?' + query,
        undefined,
        {
            signal,
        }
    )
    const result = record(response)
    return {
        items: list(result.items, parseVersion),
        total: integer(result.total),
    }
}
export async function readVersion(
    target: VersionTarget,
    row: SourceVersion,
    signal: AbortSignal
) {
    const path =
        root(target) + '/' + encodeURIComponent(row.id) + '?' + params(target)
    const content = parseContent(await requestJson(path, undefined, { signal }))
    if (
        content.sha256 !== row.sha256 ||
        content.contentType !== row.contentType ||
        content.size !== row.size
    )
        throw new Error('版本内容与摘要不符')
    return content
}
export async function restoreVersion(
    target: VersionTarget,
    row: SourceVersion,
    currentId: string
) {
    const path = root(target) + '/' + encodeURIComponent(row.id) + '/restore'
    const body: Schemas['RestoreSourceVersionVO'] = {
        currentId,
        sourceVersion: target.source.version,
        endpointId: target.endpoint?.id,
        endpointVersion: target.endpoint?.version ?? 0,
    }
    return parseVersion(await requestJson(path, body))
}
export function versionError(reason: unknown) {
    if (reason instanceof HttpError) {
        if (reason.status === 404) return '版本不存在或已超过保留范围，请刷新。'
        if (reason.status === 409)
            return '当前内容或配置已变化，请刷新后重新选择版本。'
    }
    return failureMessage(reason)
}
