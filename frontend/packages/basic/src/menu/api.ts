import { parsePermission, type Permission } from '../permission'
import type { components } from '@ontoaxis/contract/management'
import {
    parseRecordAudit,
    requestJson,
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
} from '@ontoaxis/web'
export type Menu = components['schemas']['MenuVO']
export type MenuOperation = components['schemas']['MenuOperationBindingDTO']
export type MenuOperationInput = components['schemas']['MenuOperationVO']
function parseMenu(value: unknown): Menu {
    const data = record(value)
    const menuType = parseMenuType(data.menuType)
    return {
        id: string(data.id),
        audit: parseRecordAudit(data.audit),
        parentId: nullableString(data.parentId),
        menuType,
        name: string(data.name),
        icon: string(data.icon),
        sortOrder: integer(data.sortOrder),
        enabled: boolean(data.enabled),
        routePath: nullableString(data.routePath),
        accessPermissionCode: nullableString(data.accessPermissionCode),
        operations: list(data.operations, parseMenuOperation),
    }
}
export async function fetchMenus() {
    return list(await requestJson('/api/system/menu/list'), parseMenu)
}

export async function fetchNavigation() {
    const response = await requestJson('/api/system/navigation/list')
    return list(response, parseMenu)
}

export async function fetchPermissionOptions(): Promise<Permission[]> {
    const response = await requestJson('/api/system/menu/permission-options')
    return list(response, parsePermission)
}
export async function saveMenu(
    id: string | null,
    body: components['schemas']['SaveMenuVO']
) {
    const response = await requestJson(
        id
            ? `/api/system/menu/${encodeURIComponent(id)}/update`
            : '/api/system/menu/create',
        body
    )
    return parseMenu(response)
}
export async function deleteMenu(value: Menu) {
    await requestJson(
        `/api/system/menu/${encodeURIComponent(value.id)}/delete`,
        {}
    )
}

export function parseMenuOperation(value: unknown): MenuOperation {
    const data = record(value)
    return {
        operationTypeId: string(data.operationTypeId),
        operationCode: string(data.operationCode),
        name: string(data.name),
        permissionCode: string(data.permissionCode),
        enabled: boolean(data.enabled),
        sortOrder: integer(data.sortOrder),
    }
}

export type MenuType = components['schemas']['MenuType']
export type MenuTypeOption =
    components['schemas']['ValueLabelDescriptionVOString']

/** 只接受契约中明确声明的导航类型，不按父级推断。 */
export function parseMenuType(value: unknown): MenuType {
    if (value === 'APPLICATION' || value === 'DIRECTORY' || value === 'PAGE')
        return value
    throw new Error('未知菜单类型')
}

export async function fetchMenuTypeOptions(): Promise<MenuTypeOption[]> {
    const response = await requestJson('/api/system/menu/type-options')
    return list(response, (value) => {
        const option = record(value)
        return {
            value: parseMenuType(option.value),
            label: string(option.label),
            description: string(option.description),
        }
    })
}
