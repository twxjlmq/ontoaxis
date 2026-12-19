import { parsePermission, type Permission } from '../permission'
import { parseMenuOperation, parseMenuType } from '../menu/api'
import type { components } from '@ontoaxis/contract/management'
import {
    parseDirectoryUser,
    parseRecordAudit,
    requestJson,
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
} from '@ontoaxis/web'
export type Role = components['schemas']['RoleVO']
export type Identity = components['schemas']['IdentityVO']
function parseRole(value: unknown): Role {
    const data = record(value)
    const id = string(data.id)
    if (
        !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
            id
        )
    )
        throw new Error('角色标识无效')
    return {
        id,
        audit: parseRecordAudit(data.audit),
        code: string(data.code),
        name: string(data.name),
        enabled: boolean(data.enabled),
        builtin: boolean(data.builtin),
        version: integer(data.version),
    }
}

export type Group = components['schemas']['RoleGroupVO']
const groupsUrl = (roleId: string) =>
    `/api/system/role/${encodeURIComponent(roleId)}/group`
export async function fetchGroups(roleId: string) {
    const response = await requestJson(groupsUrl(roleId) + '/list')
    return list(response, (item) => {
        const value = record(item)
        return {
            id: string(value.id),
            audit: parseRecordAudit(value.audit),
            path: string(value.path),
        } satisfies Group
    })
}
export async function bindGroup(roleId: string, groupId: string) {
    const body: components['schemas']['BindGroupVO'] = { groupId }
    await requestJson(groupsUrl(roleId) + '/bind', body)
}
export async function unbindGroup(roleId: string, id: string) {
    await requestJson(
        `${groupsUrl(roleId)}/${encodeURIComponent(id)}/unbind`,
        {}
    )
}
function parseIdentity(value: unknown): Identity {
    const data = record(value)
    return {
        issuer: string(data.issuer),
        audit: parseRecordAudit(data.audit),
        subject: string(data.subject),
        username: string(data.username),
        displayName: string(data.displayName),
    }
}
export async function fetchRoles(q: string, page: number) {
    const response = await requestJson(
        `/api/system/role/list?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
    )
    const data = record(response)
    return { items: list(data.items, parseRole), total: integer(data.total) }
}
export async function fetchMemberCandidates(
    q: string,
    page: number,
    departmentId?: string,
    usage: 'member' | 'directory' = 'member'
): Promise<components['schemas']['RoleMemberCandidatesVO']> {
    const params = new URLSearchParams({ page: String(page), pageSize: '20' })
    if (departmentId) params.set('departmentId', departmentId)
    else params.set('q', q)
    const response = await requestJson(
        `/api/system/identity-platform/${usage}/user/list?${params}`
    )
    const data = record(response)
    return {
        issuer: string(data.issuer),
        users: list(data.users, parseDirectoryUser),
        hasMore: boolean(data.hasMore),
    }
}
export async function fetchPermissions(): Promise<Permission[]> {
    const response = await requestJson('/api/system/permission/list')
    return list(response, parsePermission)
}
export async function fetchRolePermissions(roleId: string) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(roleId)}/permission/list`
    )
    return list(response, string)
}
export async function fetchMembers(roleId: string) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(roleId)}/member/list`
    )
    return list(response, parseIdentity)
}
export async function createRole(body: components['schemas']['CreateRoleVO']) {
    return parseRole(await requestJson('/api/system/role/create', body))
}
export async function updateRole(
    roleId: string,
    body: components['schemas']['UpdateRoleVO']
) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(roleId)}/update`,
        body
    )
    return parseRole(response)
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
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(value.id)}/permission/change`,
        body
    )
    return parseRole(response)
}
export async function grantPermissions(
    value: Role,
    body: components['schemas']['RolePermissionDeltaVO']
) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(value.id)}/permission/grant`,
        body
    )
    return parseRole(response)
}
export async function revokePermissions(
    value: Role,
    body: components['schemas']['RolePermissionDeltaVO']
) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(value.id)}/permission/revoke`,
        body
    )
    return parseRole(response)
}
export async function replacePermissions(
    value: Role,
    body: components['schemas']['ReplaceRolePermissionsVO']
) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(value.id)}/permission/replace`,
        body
    )
    return parseRole(response)
}
export async function assignMembers(
    roleId: string,
    body: components['schemas']['AssignRoleMembersVO']
) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(roleId)}/member/assign`,
        body
    )
    return parseRole(response)
}
export async function revokeMember(roleId: string, member: Identity) {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(roleId)}/member/revoke`,
        {
            issuer: member.issuer,
            subject: member.subject,
        }
    )
    return parseRole(response)
}

export { parseDirectoryUser }
export type { DirectoryUser } from '@ontoaxis/web'
import type { DirectoryUser } from '@ontoaxis/web'
export type DirectoryDepartment = components['schemas']['DirectoryDepartment']
export type RoleDataScope = components['schemas']['RoleDataScopeVO']
export type ScopeSave = components['schemas']['SaveRoleDataScopeVO']
export type AuthorizationMenu = components['schemas']['AuthorizationMenuVO']

export function parseDepartment(value: unknown): DirectoryDepartment {
    const data = record(value)
    return {
        id: string(data.id),
        parentId: nullableString(data.parentId),
        name: string(data.name),
        path: string(data.path),
        hasChildren: boolean(data.hasChildren),
    }
}
function parseDataScope(value: unknown): RoleDataScope {
    const data = record(value),
        mode = string(data.mode)
    if (
        mode !== 'SELF' &&
        mode !== 'DEPARTMENT' &&
        mode !== 'DEPARTMENT_AND_DESCENDANTS' &&
        mode !== 'ALL' &&
        mode !== 'CUSTOM'
    )
        throw new Error('未知数据范围')
    const version = integer(data.version)
    if (version < 0) throw new Error('数据范围版本无效')
    return {
        roleId: string(data.roleId),
        audit: parseRecordAudit(data.audit),
        mode,
        userIds: list(data.userIds, string),
        departmentIds: list(data.departmentIds, string),
        users: list(data.users, parseDirectoryUser),
        departments: list(data.departments, parseDepartment),
        version,
        editable: boolean(data.editable),
    }
}
export async function fetchDataScope(id: string): Promise<RoleDataScope> {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(id)}/data-scope`
    )
    return parseDataScope(response)
}
export async function saveDataScope(
    id: string,
    body: ScopeSave
): Promise<RoleDataScope> {
    const response = await requestJson(
        `/api/system/role/${encodeURIComponent(id)}/data-scope/save`,
        body
    )
    return parseDataScope(response)
}
export async function searchDirectoryUsers(q: string, page: number) {
    const response = await requestJson(
        `/api/system/identity-platform/user/list?q=${encodeURIComponent(q)}&page=${page}&pageSize=20`
    )
    const data = record(response)
    return {
        items: list(data.items, parseDirectoryUser),
        total: integer(data.total),
    }
}
export async function fetchDepartments(
    parentId?: string,
    usage: 'scope' | 'member' | 'directory' = 'scope'
): Promise<DirectoryDepartment[]> {
    const prefix = usage === 'scope' ? '' : `${usage}/`
    const query = parentId ? `?parentId=${encodeURIComponent(parentId)}` : ''
    const response = await requestJson(
        `/api/system/identity-platform/${prefix}department/list${query}`
    )
    return list(response, parseDepartment)
}
export async function fetchAuthorizationMenus(): Promise<AuthorizationMenu[]> {
    const response = await requestJson('/api/system/authorization-menu/list')
    return list(response, (value) => {
        const data = record(value),
            menuType = parseMenuType(data.menuType)
        const requiredPermissions = list(data.requiredPermissions, string)
        if (menuType !== 'PAGE' && requiredPermissions.length)
            throw new Error('目录不能配置权限')
        return {
            id: string(data.id),
            parentId: nullableString(data.parentId),
            name: string(data.name),
            menuType,
            icon: string(data.icon),
            requiredPermissions,
            routePath: nullableString(data.routePath),
            accessPermissionCode: nullableString(data.accessPermissionCode),
            operations: list(data.operations, parseMenuOperation),
        }
    })
}
