import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
} from '@ontoaxis/kernel'
export type Menu = components['schemas']['Menu']
export type Entry = components['schemas']['NavigationEntry']
export function menu(value: unknown): Menu {
    const v = record(value)
    const kind = v.kind
    if (kind !== 'DIRECTORY' && kind !== 'ENTRY')
        throw new Error('Invalid menu kind')
    return {
        id: string(v.id),
        parentId: nullableString(v.parentId),
        kind,
        name: string(v.name),
        icon: string(v.icon),
        sortOrder: integer(v.sortOrder),
        enabled: boolean(v.enabled),
        entryCode: nullableString(v.entryCode),
        version: integer(v.version),
    }
}
export async function fetchMenus(navigation = false) {
    return list(
        await requestJson(
            navigation ? '/api/system/navigation' : '/api/system/menus'
        ),
        menu
    )
}
export async function fetchEntries(): Promise<Entry[]> {
    return list(await requestJson('/api/system/entries'), (value) => {
        const v = record(value)
        return {
            entryCode: string(v.entryCode),
            name: string(v.name),
            path: string(v.path),
            icon: string(v.icon),
            requiredPermissions: list(v.requiredPermissions, string),
        }
    })
}
export async function saveMenu(
    id: string | null,
    body:
        | components['schemas']['MenuCreate']
        | components['schemas']['MenuUpdate']
) {
    return menu(
        await requestJson(
            id
                ? `/api/system/menus/${encodeURIComponent(id)}/update`
                : '/api/system/menus/create',
            body
        )
    )
}
export async function deleteMenu(value: Menu) {
    await requestJson(
        `/api/system/menus/${encodeURIComponent(value.id)}/delete`,
        { version: value.version }
    )
}
