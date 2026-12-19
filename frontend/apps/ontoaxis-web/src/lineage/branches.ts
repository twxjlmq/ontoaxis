import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    boolean,
    integer,
    record,
    string,
    list,
    parseRecordAudit,
} from '@ontoaxis/web'
type Schema = components['schemas']
export type Branch = Schema['LineageBranchVO']
export type Change = Schema['LineageBranchChangeVO']
export type Candidate = Schema['LineageBranchCandidateVO']
const base = '/api/lineage/branches'
export function change(value: unknown): Change {
    const v = record(value)
    return {
        kind: string(v.kind),
        resourceId: string(v.resourceId),
        baseVersion: integer(v.baseVersion),
        functionId: string(v.functionId),
        fromVersion: integer(v.fromVersion),
        toVersion: integer(v.toVersion),
    }
}
function branch(value: unknown): Branch {
    const v = record(value),
        audit = parseRecordAudit(v.audit)
    if (!audit) throw new Error('Missing branch audit')
    return {
        id: string(v.id),
        name: string(v.name),
        version: integer(v.version),
        status: string(v.status),
        changes: list(v.changes, change),
        audit,
    }
}
export async function branches(page: number, signal: AbortSignal) {
    const response = await requestJson(base + '?page=' + page, undefined, {
        signal,
    })
    return list(response, branch)
}
export async function candidates(
    kind: string,
    resourceId: string,
    signal: AbortSignal
): Promise<Candidate[]> {
    const q = new URLSearchParams({ kind, resourceId })
    const response = await requestJson(base + '/candidates?' + q, undefined, {
        signal,
    })
    return list(response, (value) => {
        const v = record(value)
        return {
            ...change(v),
            compatible: boolean(v.compatible),
            reason: string(v.reason),
        }
    })
}
export async function saveBranch(body: Schema['LineageBranchWriteVO']) {
    return branch(await requestJson(base + '/save', body))
}
export async function transition(b: Branch, operation: string) {
    const response = await requestJson(
        base + '/' + encodeURIComponent(b.id) + '/transition',
        {
            version: b.version,
            operation,
        } satisfies Schema['LineageBranchTransitionVO']
    )
    return branch(response)
}
