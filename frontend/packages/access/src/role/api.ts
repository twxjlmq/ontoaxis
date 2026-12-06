import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/platform'
export type Role = components['schemas']['Role']
export type Identity = components['schemas']['Identity']
export type Permission = components['schemas']['PermissionDefinition']
export function role(value: unknown): Role {
    const v = record(value)
    const id = string(v.id)
    if (
        !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
            id
        )
    )
        throw new Error('Invalid role ID')
    return {
        id,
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
        displayName: string(v.displayName),
    }
}
export async function fetchRoles(q: string, page: number) {
    const v = record(
        await requestJson(
            `/api/access/role/list?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
        )
    )
    return { items: list(v.items, role), total: integer(v.total) }
}
export async function fetchIdentities(q: string) {
    const v = record(
        await requestJson(
            `/api/access/identity/list?q=${encodeURIComponent(q)}&page=1&pageSize=20`
        )
    )
    return list(v.items, identity)
}
export async function fetchPermissions(): Promise<Permission[]> {
    return list(await requestJson('/api/access/permission/list'), (value) => {
        const v = record(value)
        return {
            code: string(v.code),
            name: string(v.name),
            module: string(v.module),
        }
    })
}
export async function fetchRolePermissions(roleId: string) {
    return list(
        await requestJson(
            `/api/access/role/${encodeURIComponent(roleId)}/permission/list`
        ),
        string
    )
}
export async function fetchMembers(roleId: string) {
    return list(
        await requestJson(
            `/api/access/role/${encodeURIComponent(roleId)}/member/list`
        ),
        identity
    )
}
export async function createRole(body: components['schemas']['RoleCreate']) {
    return role(await requestJson('/api/access/role/create', body))
}
export async function updateRole(
    roleId: string,
    body: components['schemas']['RoleUpdate']
) {
    return role(
        await requestJson(
            `/api/access/role/${encodeURIComponent(roleId)}/update`,
            body
        )
    )
}
export async function deleteRole(value: Role) {
    await requestJson(
        `/api/access/role/${encodeURIComponent(value.id)}/delete`,
        {}
    )
}
export async function changePermissions(
    value: Role,
    body: components['schemas']['PermissionChange']
) {
    return role(
        await requestJson(
            `/api/access/role/${encodeURIComponent(value.id)}/permission/change`,
            body
        )
    )
}
export async function grantPermissions(
    value: Role,
    body: components['schemas']['PermissionCodes']
) {
    return role(
        await requestJson(
            `/api/access/role/${encodeURIComponent(value.id)}/permission/grant`,
            body
        )
    )
}
export async function revokePermissions(
    value: Role,
    body: components['schemas']['PermissionCodes']
) {
    return role(
        await requestJson(
            `/api/access/role/${encodeURIComponent(value.id)}/permission/revoke`,
            body
        )
    )
}
export async function replacePermissions(
    value: Role,
    body: components['schemas']['RolePermissions']
) {
    return role(
        await requestJson(
            `/api/access/role/${encodeURIComponent(value.id)}/permission/replace`,
            body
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
            `/api/access/role/${encodeURIComponent(value.id)}/member/${action}`,
            {
                issuer: member.issuer,
                subject: member.subject,
            }
        )
    )
}
