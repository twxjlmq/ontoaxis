import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    parseRecordAudit,
    list,
    string,
    integer,
    boolean,
    HttpError,
} from '@ontoaxis/web'
import { connectionError, type Source } from '../api'

type Content = components['schemas']['OnlineDocumentContentVO']
export type SyncRecord = components['schemas']['OnlineDocumentRecordVO']
export type PreviewMode = 'preview' | 'snapshot'
const endpoint = (source: Source) =>
    '/api/dataconnection/data-source/' +
    encodeURIComponent(source.id) +
    '/online-document'

function parseSync(value: unknown): SyncRecord {
    const row = record(value)
    return {
        id: string(row.id),
        sourceVersion: integer(row.sourceVersion),
        scheduled: boolean(row.scheduled),
        success: boolean(row.success),
        changed: boolean(row.changed),
        contentType: string(row.contentType),
        size: integer(row.size),
        sha256: string(row.sha256),
        message: string(row.message),
        actor: string(row.actor),
        audit: parseRecordAudit(row.audit),
        elapsedMs: integer(row.elapsedMs),
        syncedAt: string(row.syncedAt),
    }
}

export async function documentHistory(
    source: Source,
    page: number,
    signal: AbortSignal
) {
    const path = endpoint(source) + '/history?page=' + page + '&pageSize=20'
    const data = record(await requestJson(path, undefined, { signal }))
    return { items: list(data.items, parseSync), total: integer(data.total) }
}

export async function syncDocument(source: Source, signal: AbortSignal) {
    const path = endpoint(source) + '/sync?version=' + source.version
    const response = await requestJson(path, {}, { signal, timeoutMs: 50000 })
    return parseSync(response)
}

export async function readDocument(
    source: Source,
    mode: PreviewMode,
    signal: AbortSignal
): Promise<Content> {
    const path = endpoint(source) + '/' + mode + '?version=' + source.version
    const response = await requestJson(path, undefined, {
        signal,
        timeoutMs: 50000,
    })
    return parseContent(response)
}
export function parseContent(value: unknown): Content {
    const row = record(value)
    return {
        contentBase64: string(row.contentBase64),
        contentType: string(row.contentType),
        size: integer(row.size),
        sha256: string(row.sha256),
        fetchedAt: string(row.fetchedAt),
        audit: parseRecordAudit(row.audit),
    }
}

export function documentError(
    error: unknown,
    mode: PreviewMode | 'sync',
    authType?: Source['authType']
) {
    if (error instanceof HttpError) {
        if (mode === 'snapshot' && error.status === 404)
            return '当前配置暂无快照，请先同步文档。'
        if (error.status === 424 && authType === 'FEISHU')
            return '飞书授权失败，请在编辑数据源中重新登录飞书并核对文档访问权限。'
        if (error.status === 413) return '文档为空或超过 4 MiB。'
        if (error.status === 415)
            return '请提供 UTF-8 文本、Markdown、CSV 或 PDF 文档直链。'
        if (error.status === 409) return '来源或快照已变更，请刷新后重试。'
    }
    return connectionError(error, 'online-document')
}

export const formatBytes = (bytes: number) =>
    bytes < 1024
        ? bytes + ' B'
        : bytes < 1024 * 1024
          ? (bytes / 1024).toFixed(1) + ' KiB'
          : (bytes / 1024 / 1024).toFixed(2) + ' MiB'

/** 仅为 PDF 生成受限类型的 Blob。其余文档交由 Vue 插值展示，绝不作为 HTML 解析。 */
export function decodeDocument(content: Content, allowJson = false) {
    const { contentBase64, ...metadata } = content
    if (
        content.size < 1 ||
        content.size > 4194304 ||
        contentBase64.length !== Math.ceil(content.size / 3) * 4
    )
        throw new Error('Invalid document length')
    const binary = atob(contentBase64)
    if (binary.length !== content.size) throw new Error('Invalid document size')
    const data = new Uint8Array(binary.length)
    for (let i = 0; i < binary.length; i++) data[i] = binary.charCodeAt(i)
    if (
        content.contentType === 'application/pdf' &&
        binary.startsWith('%PDF-')
    ) {
        const pdf = URL.createObjectURL(
            new Blob([data], { type: 'application/pdf' })
        )
        return { ...metadata, pdf, text: '', truncated: false }
    }
    if (
        !(allowJson && content.contentType === 'application/json') &&
        !['text/plain', 'text/markdown', 'text/csv'].includes(
            content.contentType
        )
    )
        throw new Error('Unsupported document')
    const text = new TextDecoder('utf-8', { fatal: true }).decode(data)
    const limit = 100000
    return {
        ...metadata,
        pdf: '',
        text: text.slice(0, limit),
        truncated: text.length > limit,
    }
}
