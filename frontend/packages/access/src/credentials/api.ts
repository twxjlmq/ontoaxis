import type { components } from '@ontoaxis/contract/management'
import {
    parseRecordAudit,
    requestJson,
    record,
    string,
    integer,
    boolean,
    nullableString,
    list,
    parseDirectoryUser,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Credential = Schemas['CredentialVO']
export type MachineRole = Schemas['MachineRoleVO']
export type CredentialScope = Schemas['CredentialScopeVO']
export type MachineApplication = Schemas['MachineApplicationVO']
export type TokenInput = Schemas['CreateTokenVO']
export type Action = 'rotate' | 'revoke' | 'disable' | 'enable' | 'invalidate'
export const machinePath = '/system/machine-applications'
const machines = '/api/access/machine-application'
const personal = '/api/access/personal-token'

function parseCredential(value: unknown): Credential {
    const data = record(value)
    return {
        id: string(data.id),
        audit: parseRecordAudit(data.audit),
        name: string(data.name),
        ownerName: string(data.ownerName),
        ownerSubject: string(data.ownerSubject),
        validAfter: string(data.validAfter),
        roleId: nullableString(data.roleId ?? null),
        purpose: nullableString(data.purpose ?? null),
        clientId: nullableString(data.clientId ?? null),
        revokedAt: nullableString(data.revokedAt ?? null),
        expiresAt: nullableString(data.expiresAt ?? null),
        lastUsedAt: nullableString(data.lastUsedAt ?? null),
        version: integer(data.version),
        scopes: list(data.scopes, string),
    }
}
function parseScope(value: unknown): CredentialScope {
    const data = record(value)
    return { code: string(data.code), name: string(data.name) }
}
export async function fetchCredentials(machine: boolean, page: number) {
    const data = record(
        await requestJson(
            (machine ? machines : personal) +
                '/list?page=' +
                page +
                '&pageSize=20'
        )
    )
    return {
        items: list(data.items, parseCredential),
        total: integer(data.total),
    }
}
export async function fetchScopes() {
    return list(await requestJson(personal + '/scopes'), parseScope)
}
export async function fetchRoles(): Promise<MachineRole[]> {
    return list(await requestJson(machines + '/roles'), (value) => {
        const data = record(value)
        return {
            id: string(data.id),
            name: string(data.name),
            disabledReason: nullableString(data.disabledReason ?? null),
            scopes: list(data.scopes, parseScope),
        }
    })
}
export async function fetchMachineClients(
    query: string,
    page: number
): Promise<Schemas['MachineClientOptionsVO']> {
    const params = new URLSearchParams({
        query,
        page: String(page),
        pageSize: '50',
    })
    const data = record(await requestJson(machines + '/clients?' + params))
    return {
        clientIds: list(data.clientIds, string),
        hasMore: boolean(data.hasMore),
    }
}
export async function fetchOwners(query: string) {
    const result = record(
        await requestJson(
            machines +
                '/owners?page=1&pageSize=20&query=' +
                encodeURIComponent(query)
        )
    )
    return list(result.items, parseDirectoryUser).filter((user) => user.enabled)
}
export async function createToken(body: TokenInput) {
    return string(record(await requestJson(personal + '/create', body)).token)
}
export async function saveMachine(
    id: string | undefined,
    body: MachineApplication
) {
    await requestJson(
        machines + (id ? '/' + encodeURIComponent(id) + '/update' : '/create'),
        body
    )
}
export async function changeCredential(row: Credential, action: Action) {
    const base = row.clientId ? machines : personal
    const body: Schemas['CredentialVersionVO'] | Schemas['EnableMachineVO'] =
        action === 'enable'
            ? { version: row.version, clientId: string(row.clientId) }
            : { version: row.version }
    const result = await requestJson(
        base + '/' + encodeURIComponent(row.id) + '/' + action,
        body
    )
    return action === 'rotate' ? string(record(result).token) : ''
}
