import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import { endpoint } from './api'
type Schema = components['schemas']
export type Session = Schema['AgentSessionVO']
export type SessionTurn = Schema['AgentSessionTurnVO']
export type Restored = { sessionId: string; turns: SessionTurn[] }
async function query(
    id: string,
    release: number,
    page: number,
    signal: AbortSignal,
    sessionId = ''
) {
    const params = new URLSearchParams({
        release: String(release),
        page: String(page),
        pageSize: '20',
    })
    const url =
        endpoint(id) +
        '/sessions' +
        (sessionId ? '/' + encodeURIComponent(sessionId) : '')
    const response = await requestJson(url + '?' + params, undefined, {
        signal,
    })
    return record(response)
}
export async function listSessions(
    id: string,
    release: number,
    page: number,
    signal: AbortSignal
) {
    const r = await query(id, release, page, signal)
    return {
        total: integer(r.total),
        items: list(r.items, (v): Session => {
            const s = record(v)
            return {
                sessionId: string(s.sessionId),
                release: integer(s.release),
                runs: integer(s.runs),
                retained: integer(s.retained),
                lastTime: string(s.lastTime),
            }
        }),
    }
}
export async function readSession(
    id: string,
    release: number,
    sessionId: string,
    page: number,
    signal: AbortSignal
) {
    const r = await query(id, release, page, signal, sessionId)
    return {
        total: integer(r.total),
        items: list(r.items, (v): SessionTurn => {
            const s = record(v),
                retained = boolean(s.retained)
            return {
                requestId: string(s.requestId),
                status: string(s.status),
                question: retained ? string(s.question) : '',
                answer: retained ? string(s.answer) : '',
                retained,
                helpful: s.helpful == null ? null : boolean(s.helpful),
                createdAt: string(s.createdAt),
            }
        }),
    }
}
export function forget(id: string, release: number, sessionId: string) {
    return requestJson(endpoint(id) + '/forget', {
        sessionId,
        release,
    } satisfies Schema['AgentForgetVO'])
}
