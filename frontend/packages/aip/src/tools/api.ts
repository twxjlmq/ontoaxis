import { list, integer, record, requestJson, string } from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'
import type { Query } from './bindings'
type Schema = components['schemas']
export type SearchResult = Pick<
    Schema['ObjectInstanceVO'],
    'id' | 'title' | 'properties' | 'businessKey'
>
export type Relationship = Pick<
    Schema['LinkInstanceVO'],
    'id' | 'sourceTitle' | 'targetTitle' | 'forwardName' | 'properties'
>
export type FunctionInput = Schema['ChatFunctionVO']
export type Proposal = Schema['ChatActionVO']
function endpoint(session: string, kind: string, id: string) {
    return (
        '/api/aip/chat/' +
        encodeURIComponent(session) +
        '/' +
        kind +
        '/' +
        encodeURIComponent(id)
    )
}
function values(value: unknown) {
    return Object.fromEntries(
        Object.entries(record(value)).map(([key, v]) => [key, string(v)])
    )
}
export async function searchObjects(
    session: string,
    id: string,
    query: Query,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(session, 'objects', id),
        query,
        { signal }
    )
    const data = record(response)
    return {
        total: integer(data.total),
        items: list(data.items, (value): SearchResult => {
            const r = record(value)
            return {
                id: string(r.id),
                title: string(r.title),
                businessKey: string(r.businessKey),
                properties: values(r.properties),
            }
        }),
    }
}
export async function searchLinks(
    session: string,
    id: string,
    objectId: string,
    page: number,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(session, 'links', id),
        { objectId, page, pageSize: 20 } satisfies Schema['ChatLinksVO'],
        { signal }
    )
    const data = record(response)
    return {
        total: integer(data.total),
        items: list(data.items, (value): Relationship => {
            const r = record(value)
            return {
                id: string(r.id),
                sourceTitle: string(r.sourceTitle),
                targetTitle: string(r.targetTitle),
                forwardName: string(r.forwardName),
                properties: values(r.properties),
            }
        }),
    }
}
export async function runFunction(
    session: string,
    id: string,
    input: FunctionInput,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(session, 'function', id),
        input,
        { signal }
    )
    const data = record(response)
    const run = record(data.run)
    return {
        value: string(data.value),
        elapsedUs: integer(run.elapsedUs),
        id: string(run.id),
        status: string(run.status),
    }
}
export async function previewAction(
    session: string,
    id: string,
    proposal: Proposal,
    signal: AbortSignal
) {
    const response = await requestJson(
        endpoint(session, 'action', id) + '/preview',
        proposal,
        { signal }
    )
    const data = record(response)
    const token = string(data.token)
    const expiresAt = Date.parse(string(data.expiresAt))
    if (!token || !Number.isFinite(expiresAt))
        throw new Error('Invalid action preview')
    return { token, expiresAt, result: data.result }
}
export function confirmAction(
    session: string,
    id: string,
    proposal: Proposal,
    token: string
) {
    return requestJson(endpoint(session, 'action', id) + '/confirm', {
        proposal,
        token,
        confirmed: true,
    } satisfies Schema['ChatConfirmVO'])
}
