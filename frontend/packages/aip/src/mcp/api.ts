import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    integer,
    boolean,
    list,
    string,
} from '@ontoaxis/web'

type S = components['schemas']
export type Confirmation = S['McpConfirmationVO']
export type Detail = S['McpConfirmationDetailVO']
const base = '/api/aip/mcp/confirmations'
function parseRow(value: unknown): Confirmation {
    const r = record(value)
    return {
        id: string(r.id),
        actionId: string(r.actionId),
        name: string(r.name),
        version: integer(r.version),
        effect: string(r.effect),
        approvalRequired: boolean(r.approvalRequired),
        credentialId: string(r.credentialId),
        createdAt: string(r.createdAt),
        expiresAt: string(r.expiresAt),
    }
}
function values(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([key, v]) => [key, string(v)])
    )
}
export async function pending(page: number, signal: AbortSignal) {
    const response = await requestJson(
        base + '?page=' + page + '&pageSize=20',
        undefined,
        {
            signal,
        }
    )
    const data = record(response)
    return { items: list(data.items, parseRow), total: integer(data.total) }
}
export async function inspect(
    id: string,
    signal: AbortSignal
): Promise<Detail> {
    const response = await requestJson(
        base + '/' + encodeURIComponent(id),
        undefined,
        {
            signal,
        }
    )
    const data = record(response)
    const confirmation = parseRow(data.confirmation),
        req = record(data.request),
        preview = record(data.preview)
    if (confirmation.id !== id || confirmation.version !== req.version)
        throw new Error('动作确认信息与请求不一致')
    return {
        confirmation,
        request: {
            requestId: string(req.requestId),
            version: integer(req.version),
            objectId: string(req.objectId),
            objectVersion: integer(req.objectVersion),
            targetId: string(req.targetId),
            targetVersion: integer(req.targetVersion),
            linkId: string(req.linkId),
            linkVersion: integer(req.linkVersion),
            values: values(req.values),
        },
        preview: {
            before: values(preview.before),
            after: values(preview.after),
            objectId: string(preview.objectId),
            objectVersion: integer(preview.objectVersion),
            linkId: string(preview.linkId),
        },
    }
}
export async function decide(
    id: string,
    action: 'confirm' | 'reject'
): Promise<S['McpConfirmationStatusVO']> {
    const response = await requestJson(
        base + '/' + encodeURIComponent(id) + '/' + action,
        {}
    )
    const data = record(response)
    if (string(data.id) !== id) throw new Error('动作确认结果不匹配')
    return { id, status: string(data.status) }
}
