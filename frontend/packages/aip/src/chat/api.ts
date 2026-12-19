import {
    integer,
    list,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'

type Schema = components['schemas']
export type Session = Schema['ChatSummaryVO']
export type Conversation = Schema['ChatDetailVO']
export type Message = Schema['ChatMessageVO']
export type Ask = Schema['ChatAskVO']
export type Source = Pick<
    Schema['WikiSummaryVO'],
    'title' | 'id' | 'release' | 'topic'
>
export const path = '/aip/chat'
const base = '/api/aip/chat'
const url = (id: string) => base + '/' + encodeURIComponent(id)
function audit(value: unknown) {
    const parsed = parseRecordAudit(value)
    if (!parsed) throw new Error('Missing audit')
    return parsed
}
function session(value: unknown): Session {
    const row = record(value)
    return {
        id: string(row.id),
        title: string(row.title),
        version: integer(row.version),
        audit: audit(row.audit),
    }
}
function message(value: unknown): Message {
    const row = record(value)
    const status = string(row.status)
    if (status !== 'MODEL' && status !== 'SEARCH' && status !== 'UNAVAILABLE')
        throw new Error('Invalid message')
    return {
        id: string(row.id),
        question: string(row.question),
        answer: string(row.answer),
        model: string(row.model),
        status,
        audit: audit(row.audit),
        citations: list(row.citations, (v) => {
            const c = record(v)
            return {
                id: string(c.id),
                release: integer(c.release),
                title: string(c.title),
                source: string(c.source),
            }
        }),
    }
}
export function conversation(value: unknown): Conversation {
    const row = record(value)
    return {
        summary: session(row.summary),
        messages: list(row.messages, message),
    }
}
async function find<T>(
    endpoint: string,
    query: string,
    page: number,
    parse: (v: unknown) => T,
    signal: AbortSignal
) {
    const params = new URLSearchParams({
        q: query,
        page: String(page),
        pageSize: '20',
    })
    const response = await requestJson(endpoint + params, undefined, { signal })
    const data = record(response)
    return { items: list(data.items, parse), total: integer(data.total) }
}
export function fetchSessions(
    query: string,
    page: number,
    signal: AbortSignal
) {
    return find(base + '/list?', query, page, session, signal)
}
export function fetchSources(query: string, page: number, signal: AbortSignal) {
    return find(
        '/api/wiki/article/list?published=true&',
        query,
        page,
        (v): Source => {
            const row = record(v)
            return {
                title: string(row.title),
                topic: string(row.topic),
                id: string(row.id),
                release: integer(row.release),
            }
        },
        signal
    )
}
export async function fetchConversation(id: string, signal: AbortSignal) {
    const response = await requestJson(url(id) + '/detail', undefined, {
        signal,
    })
    return conversation(response)
}
export async function createSession(title: string) {
    const response = await requestJson(base + '/create', {
        title,
    } satisfies Schema['ChatCreateVO'])
    return conversation(response)
}
export function deleteSession(row: Session) {
    return requestJson(url(row.id) + '/delete', {
        version: row.version,
    } satisfies Schema['ChatVersionVO'])
}
export async function ask(id: string, body: Ask) {
    return conversation(await requestJson(url(id) + '/ask', body))
}
export async function fetchModels(signal: AbortSignal) {
    return list(
        await requestJson('/api/system/llm-provider/models', undefined, {
            signal,
        }),
        (v) => {
            const row = record(v)
            return {
                id: string(row.id),
                name: string(row.name),
                models: list(row.models, string),
                version: integer(row.version),
            } satisfies Required<Schema['ModelChoiceVO']>
        }
    ).flatMap((row) =>
        row.models.map((name) => ({
            key: JSON.stringify([row.id, row.version, name]),
            providerId: row.id,
            providerVersion: row.version,
            model: name,
            label: row.name + ' · ' + name,
        }))
    )
}
