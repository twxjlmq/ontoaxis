import { menuOperation, parseMenuType } from '../menu/api'
import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/platform'
export type Role = components['schemas']['RoleVO']
export type Identity = components['schemas']['IdentityVO']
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
            `/api/system/role/list?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
        )
    )
    return { items: list(v.items, role), total: integer(v.total) }
}
export async function fetchIdentities(q: string) {
    const v = record(
        await requestJson(
            `/api/system/identity/list?q=${encodeURIComponent(q)}&page=1&pageSize=20`
        )
    )
    return list(v.items, identity)
}
export async function fetchPermissions(): Promise<Permission[]> {
    return list(await requestJson('/api/system/permission/list'), (value) => {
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
            `/api/system/role/${encodeURIComponent(roleId)}/permission/list`
        ),
        string
    )
}
export async function fetchMembers(roleId: string) {
    return list(
        await requestJson(
            `/api/system/role/${encodeURIComponent(roleId)}/member/list`
        ),
        identity
    )
}
export async function createRole(body: components['schemas']['CreateRoleVO']) {
    return role(await requestJson('/api/system/role/create', body))
}
export async function updateRole(
    roleId: string,
    body: components['schemas']['UpdateRoleVO']
) {
    return role(
        await requestJson(
            `/api/system/role/${encodeURIComponent(roleId)}/update`,
            body
        )
    )
}
export async function deleteRole(value: Role) {
    await requestJson(
        `/api/system/role/${encodeURIComponent(value.id)}/delete`,
        {}
    )
}
export async function changePermissions(
    value: Role,
    body: components['schemas']['RolePermissionChangeVO']
) {
    return role(
        await requestJson(
            `/api/system/role/${encodeURIComponent(value.id)}/permission/change`,
            body
        )
    )
}
export async function grantPermissions(
    value: Role,
    body: components['schemas']['RolePermissionDeltaVO']
) {
    return role(
        await requestJson(
            `/api/system/role/${encodeURIComponent(value.id)}/permission/grant`,
            body
        )
    )
}
export async function revokePermissions(
    value: Role,
    body: components['schemas']['RolePermissionDeltaVO']
) {
    return role(
        await requestJson(
            `/api/system/role/${encodeURIComponent(value.id)}/permission/revoke`,
            body
        )
    )
}
export async function replacePermissions(
    value: Role,
    body: components['schemas']['ReplaceRolePermissionsVO']
) {
    return role(
        await requestJson(
            `/api/system/role/${encodeURIComponent(value.id)}/permission/replace`,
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
            `/api/system/role/${encodeURIComponent(value.id)}/member/${action}`,
            {
                issuer: member.issuer,
                subject: member.subject,
            }
        )
    )
}

export type DirectoryUser = components['schemas']['DirectoryUser']
export type DirectoryDepartment = components['schemas']['DirectoryDepartment']
export type RoleDataScope = components['schemas']['RoleDataScopeVO']
export type ScopeSave = components['schemas']['SaveRoleDataScopeVO']
export type AuthorizationMenu = components['schemas']['AuthorizationMenuVO']

function directoryUser(value: unknown): DirectoryUser {
    const v = record(value)
    return {
        id: string(v.id),
        username: string(v.username),
        displayName: string(v.displayName),
        enabled: boolean(v.enabled),
    }
}
function department(value: unknown): DirectoryDepartment {
    const v = record(value)
    return {
        id: string(v.id),
        parentId: v.parentId === null ? null : string(v.parentId),
        name: string(v.name),
        path: string(v.path),
        hasChildren: boolean(v.hasChildren),
    }
}
function dataScope(value: unknown): RoleDataScope {
    const v = record(value),
        mode = string(v.mode)
    if (
        mode !== 'SELF' &&
        mode !== 'DEPARTMENT' &&
        mode !== 'DEPARTMENT_AND_DESCENDANTS' &&
        mode !== 'ALL' &&
        mode !== 'CUSTOM'
    )
        throw new Error('未知数据范围')
    const version = integer(v.version)
    if (version < 0) throw new Error('数据范围版本无效')
    return {
        roleId: string(v.roleId),
        mode,
        userIds: list(v.userIds, string),
        departmentIds: list(v.departmentIds, string),
        users: list(v.users, directoryUser),
        departments: list(v.departments, department),
        version,
        editable: boolean(v.editable),
    }
}
export async function fetchDataScope(id: string): Promise<RoleDataScope> {
    return dataScope(
        await requestJson(
            `/api/system/role/${encodeURIComponent(id)}/data-scope`
        )
    )
}
export async function saveDataScope(
    id: string,
    body: ScopeSave
): Promise<RoleDataScope> {
    return dataScope(
        await requestJson(
            `/api/system/role/${encodeURIComponent(id)}/data-scope/save`,
            body
        )
    )
}
export async function searchDirectoryUsers(q: string, page: number) {
    const v = record(
        await requestJson(
            `/api/system/identity-platform/user/list?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
        )
    )
    return { items: list(v.items, directoryUser), total: integer(v.total) }
}
export async function fetchDepartments(
    parentId?: string
): Promise<DirectoryDepartment[]> {
    return list(
        await requestJson(
            `/api/system/identity-platform/department/list${parentId ? `?parentId=${encodeURIComponent(parentId)}` : ''}`
        ),
        department
    )
}
export async function fetchAuthorizationMenus(): Promise<AuthorizationMenu[]> {
    return list(
        await requestJson('/api/system/authorization-menu/list'),
        (value) => {
            const v = record(value),
                menuType = parseMenuType(v.menuType)
            const requiredPermissions = list(v.requiredPermissions, string)
            if (menuType !== 'PAGE' && requiredPermissions.length)
                throw new Error('目录不能配置权限')
            return {
                id: string(v.id),
                parentId: v.parentId === null ? null : string(v.parentId),
                name: string(v.name),
                menuType,
                icon: string(v.icon),
                entryCode: v.entryCode === null ? null : string(v.entryCode),
                requiredPermissions,
                routePath: v.routePath === null ? null : string(v.routePath),
                accessPermissionCode:
                    v.accessPermissionCode === null
                        ? null
                        : string(v.accessPermissionCode),
                operations: list(v.operations, menuOperation),
            }
        }
    )
}
