import {
    downloadFile,
    integer,
    list,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'

const base = '/api/dataconnection/file'
const uuid = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i
const header = /^【PDF 原件 ([0-9a-f-]{36})】\r?\n/i
export function original(body: string) {
    const id = header.exec(body)?.[1]
    return id && uuid.test(id) ? id : undefined
}
export function pagesOf(body: string) {
    return [
        ...new Set(
            Array.from(
                body.matchAll(/^【PDF 第 ([1-9]\d{0,5}) 页】\r?$/gm),
                (m) => Number(m[1])
            )
        ),
    ]
}
export function displayBody(body: string) {
    return original(body)
        ? body
              .replace(header, '')
              .replace(/^【PDF 第 (\d+) 页】\r?$/gm, '### 第 $1 页')
        : body
}
export type PdfFile = Pick<
    components['schemas']['SourceFileVO'],
    'id' | 'name' | 'size'
>
export async function files(page: number, query: string, signal: AbortSignal) {
    const params = new URLSearchParams({
        page: String(page),
        pageSize: '20',
        query: query.trim(),
        pdfOnly: 'true',
        allFolders: 'true',
    })
    const response = await requestJson(base + '/list?' + params, undefined, {
        signal,
    })
    const data = record(response)
    return {
        total: integer(data.total),
        items: list(data.items, (raw) => {
            const r = record(raw)
            return {
                id: string(r.id),
                name: string(r.name),
                size: integer(r.size),
            }
        }).filter((f) => uuid.test(f.id) && /\.pdf$/i.test(f.name)),
    }
}

export async function openDocument(id: string, signal: AbortSignal) {
    if (!uuid.test(id)) throw new Error('Invalid original')
    const blob = await downloadFile(base + '/' + id + '/download', signal)
    signal.throwIfAborted()
    if (
        blob.size > 20 * 1024 * 1024 ||
        (await blob.slice(0, 5).text()) !== '%PDF-'
    )
        throw new Error('Invalid PDF')
    const [pdf, worker, buffer] = await Promise.all([
        import('pdfjs-dist'),
        import('pdfjs-dist/build/pdf.worker.min.mjs?url'),
        blob.arrayBuffer(),
    ])
    signal.throwIfAborted()
    pdf.GlobalWorkerOptions.workerSrc = worker.default
    const task = pdf.getDocument({
        data: new Uint8Array(buffer),
        stopAtErrors: true,
        useWasm: false,
        maxImageSize: 16000000,
        enableXfa: false,
        useSystemFonts: true,
    })
    signal.addEventListener(
        'abort',
        () => {
            void task.destroy()
        },
        { once: true }
    )
    try {
        const doc = await task.promise
        signal.throwIfAborted()
        return doc
    } catch (e) {
        if (!signal.aborted) await task.destroy()
        throw e
    }
}

export type DocumentHandle = Awaited<ReturnType<typeof openDocument>>

/** 按原始页号生成可复核的版面标记，保留无文本页的页码间隔。 */
export async function extract(
    doc: DocumentHandle,
    id: string,
    first: number,
    last: number,
    signal: AbortSignal
) {
    let text = '【PDF 原件 ' + id + '】'
    if (first < 1 || first > last || last > doc.numPages || last - first >= 100)
        throw new Error('Range')
    for (let page = first; page <= last; page++) {
        signal.throwIfAborted()
        const source = await doc.getPage(page)
        const content = await source.getTextContent()
        const parts: string[] = []
        for (const item of content.items) {
            if ('str' in item) parts.push(item.str + (item.hasEOL ? '\n' : ''))
        }
        source.cleanup()
        const body = parts
            .join('')
            .replace(/\0/g, '')
            .trim()
            .replace(/^【PDF (第|原件)/gm, '〔PDF $1')
        if (body) text += '\n【PDF 第 ' + page + ' 页】\n' + body
        if (text.length > 50000) throw new RangeError()
    }
    signal.throwIfAborted()
    if (!text.includes('\n')) throw new Error('Empty')
    return text
}
