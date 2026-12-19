import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    uploadFile,
    downloadFile,
    record,
    parseRecordAudit,
    list,
    string,
    integer,
    boolean,
    nullableString,
} from '@ontoaxis/web'
type Schemas = components['schemas']
export type SourceFile = Schemas['SourceFileVO']
export type Folder = Schemas['SourceFolderVO']
export type Quota = Schemas['SourceFileQuotaVO']
export const labels: Record<SourceFile['state'], string> = {
    UPLOADING: '上传中',
    READY: '待绑定',
    BOUND: '已绑定',
    REMOVING: '待清理',
    REMOVED: '已删除',
}
const base = '/api/dataconnection/file'
const folders = base + '-folder'

function parseFolder(value: unknown): Folder {
    const row = record(value)
    return {
        id: string(row.id),
        name: string(row.name),
        parentId: nullableString(row.parentId ?? null),
        audit: parseRecordAudit(row.audit),
        version: integer(row.version),
    }
}
export async function fetchFolders(signal: AbortSignal) {
    const response = await requestJson(folders + '/list', undefined, { signal })
    return list(response, parseFolder)
}
export async function createFolder(name: string, parentId: string | null) {
    const body: Schemas['CreateSourceFolderVO'] = { name, parentId }
    return parseFolder(await requestJson(folders + '/create', body))
}
export async function updateFolder(
    folder: Folder,
    name: string,
    parentId: string | null
) {
    const body: Schemas['UpdateSourceFolderVO'] = {
        name,
        parentId,
        version: folder.version,
    }
    await requestJson(
        folders + '/' + encodeURIComponent(folder.id) + '/update',
        body
    )
}
export async function deleteFolder(folder: Folder) {
    const body: Schemas['DeleteSourceFolderVO'] = { version: folder.version }
    await requestJson(
        folders + '/' + encodeURIComponent(folder.id) + '/delete',
        body
    )
}
export async function renameFile(file: SourceFile, name: string) {
    const body: Schemas['RenameSourceFileVO'] = { name, version: file.version }
    await requestJson(
        base + '/' + encodeURIComponent(file.id) + '/rename',
        body
    )
}
function versions(files: SourceFile[]) {
    return files.map(({ id, version }) => ({ id, version }))
}
export async function moveFiles(files: SourceFile[], folderId: string | null) {
    const body: Schemas['MoveSourceFilesVO'] = {
        files: versions(files),
        folderId,
    }
    await requestJson(base + '/move', body)
}
export async function deleteFiles(files: SourceFile[]) {
    const body: Schemas['DeleteSourceFilesVO'] = { files: versions(files) }
    await requestJson(base + '/batch-delete', body)
}

function parseFile(value: unknown): SourceFile {
    const row = record(value)
    const state = string(row.state)
    if (!Object.hasOwn(labels, state)) throw new Error('Invalid file state')
    return {
        id: string(row.id),
        name: string(row.name),
        originalName: string(row.originalName),
        folderId: nullableString(row.folderId ?? null),
        state: state as SourceFile['state'],
        size: integer(row.size),
        sha256: nullableString(row.sha256 ?? null),
        removable: boolean(row.removable),
        audit: parseRecordAudit(row.audit),
        version: integer(row.version),
    }
}
export async function fetchFiles(
    query: string,
    page: number,
    folderId: string,
    allFolders: boolean,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        query,
        page: String(page),
        allFolders: String(allFolders),
        ...(folderId && !allFolders ? { folderId } : {}),
        pageSize: '20',
    })
    const [rows, usage] = await Promise.all([
        requestJson(base + '/list?' + params, undefined, { signal }),
        requestJson(base + '/quota', undefined, { signal }),
    ])
    const data = record(rows),
        q = record(usage)
    const quota: Quota = {
        available: boolean(q.available),
        limit: integer(q.limit),
        quota: integer(q.quota),
        used: integer(q.used),
    }
    return {
        items: list(data.items, parseFile),
        total: integer(data.total),
        quota,
    }
}
export async function upload(
    file: File,
    folderId: string,
    signal: AbortSignal,
    automatic?: { sourceId: string } | { sourceName: string }
) {
    const params = new URLSearchParams({ name: file.name })
    if (folderId) params.set('folderId', folderId)
    else if (automatic) {
        if ('sourceId' in automatic)
            params.set('documentSourceId', automatic.sourceId)
        else params.set('documentSourceName', automatic.sourceName)
    }
    const response = await uploadFile(base + '/upload?' + params, file, {
        timeoutMs: 180000,
        signal,
    })
    return parseFile(response)
}
export async function download(row: SourceFile, signal: AbortSignal) {
    const blob = await downloadFile(
        base + '/' + encodeURIComponent(row.id) + '/download',
        signal
    )
    if (blob.size !== row.size) throw new Error('Invalid file length')
    const link = document.createElement('a')
    link.href = URL.createObjectURL(blob)
    link.download = row.name
    link.click()
    window.setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
export async function removeFile(row: SourceFile) {
    const body: Schemas['DeleteSourceFileVO'] = { version: row.version }
    await requestJson(base + '/' + encodeURIComponent(row.id) + '/delete', body)
}
