import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/kernel'
export type Role = components['schemas']['Role']
export type Identity = components['schemas']['Identity']
export type Permission = components['schemas']['PermissionDefinition']
export function role(value: unknown): Role {
    const v = record(value)
    return {
        code: string(v.code),
        name: string(v.name),
        enabled: boolean(v.enabled),
        builtin: boolean(v.builtin),
        version: integer(v.version),
    }
}
export function identity(value: unknown): Identity {
    const v = record(value)
    return {
        issuer: string(v.issuer),
        subject: string(v.subject),
        username: string(v.username),
    }
}
export async function fetchRoles(q: string, page: number) {
    const v = record(
        await requestJson(
            `/api/access/roles?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
        )
    )
    return { items: list(v.items, role), total: integer(v.total) }
}
export async function fetchIdentities(q: string) {
    const v = record(
        await requestJson(
            `/api/access/identities?q=${encodeURIComponent(q)}&page=1&pageSize=20`
        )
    )
    return list(v.items, identity)
}
export async function fetchPermissions(): Promise<Permission[]> {
    return list(await requestJson('/api/access/permissions'), (value) => {
        const v = record(value)
        return {
            code: string(v.code),
            name: string(v.name),
            module: string(v.module),
        }
    })
}
export async function fetchCapabilities() {
    return list(await requestJson('/api/access/capabilities'), string)
}
export async function fetchRolePermissions(code: string) {
    return list(
        await requestJson(
            `/api/access/roles/${encodeURIComponent(code)}/permissions`
        ),
        string
    )
}
export async function fetchMembers(code: string) {
    return list(
        await requestJson(
            `/api/access/roles/${encodeURIComponent(code)}/members`
        ),
        identity
    )
}
export async function createRole(body: components['schemas']['RoleCreate']) {
    return role(await requestJson('/api/access/roles/create', body))
}
export async function updateRole(
    code: string,
    body: components['schemas']['RoleUpdate']
) {
    return role(
        await requestJson(
            `/api/access/roles/${encodeURIComponent(code)}/update`,
            body
        )
    )
}
export async function deleteRole(value: Role) {
    await requestJson(
        `/api/access/roles/${encodeURIComponent(value.code)}/delete`,
        { version: value.version }
    )
}
export async function savePermissions(value: Role, permissionCodes: string[]) {
    return role(
        await requestJson(
            `/api/access/roles/${encodeURIComponent(value.code)}/permissions`,
            { permissionCodes, version: value.version }
        )
    )
}
export async function changeMember(
    value: Role,
    member: Identity,
    action: 'assign' | 'revoke'
) {
    return role(
        await requestJson(
            `/api/access/roles/${encodeURIComponent(value.code)}/members/${action}`,
            {
                issuer: member.issuer,
                subject: member.subject,
                version: value.version,
            }
        )
    )
}
