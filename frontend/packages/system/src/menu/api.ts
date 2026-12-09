import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
} from '@ontoaxis/platform'
export type Menu = components['schemas']['MenuVO']
export type Permission = components['schemas']['PermissionDefinition']
export type MenuOperation = components['schemas']['MenuOperationBindingDTO']
export type MenuOperationInput = components['schemas']['MenuOperationVO']
export function menu(value: unknown): Menu {
    const v = record(value)
    const menuType = parseMenuType(v.menuType)
    return {
        id: string(v.id),
        parentId: nullableString(v.parentId),
        menuType,
        name: string(v.name),
        icon: string(v.icon),
        sortOrder: integer(v.sortOrder),
        enabled: boolean(v.enabled),
        entryCode: nullableString(v.entryCode),
        routePath: nullableString(v.routePath),
        accessPermissionCode: nullableString(v.accessPermissionCode),
        operations: list(v.operations, menuOperation),
        version: integer(v.version),
    }
}
export async function fetchMenus(navigation = false) {
    return list(
        await requestJson(
            navigation ? '/api/system/navigation/list' : '/api/system/menu/list'
        ),
        menu
    )
}
export async function fetchPermissionOptions(): Promise<Permission[]> {
    return list(
        await requestJson('/api/system/menu/permission-options'),
        (value) => {
            const v = record(value)
            return {
                code: string(v.code),
                name: string(v.name),
                module: string(v.module),
            }
        }
    )
}
export async function saveMenu(
    id: string | null,
    body: components['schemas']['SaveMenuVO']
) {
    return menu(
        await requestJson(
            id
                ? `/api/system/menu/${encodeURIComponent(id)}/update`
                : '/api/system/menu/create',
            body
        )
    )
}
export async function deleteMenu(value: Menu) {
    await requestJson(
        `/api/system/menu/${encodeURIComponent(value.id)}/delete`,
        {}
    )
}

export function menuOperation(value: unknown): MenuOperation {
    const v = record(value)
    return {
        operationTypeId: string(v.operationTypeId),
        operationCode: string(v.operationCode),
        name: string(v.name),
        permissionCode: string(v.permissionCode),
        enabled: boolean(v.enabled),
        sortOrder: integer(v.sortOrder),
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
    return list(await requestJson('/api/system/menu/type-options'), (value) => {
        const option = record(value)
        return {
            value: parseMenuType(option.value),
            label: string(option.label),
            description: string(option.description),
        }
    })
}
