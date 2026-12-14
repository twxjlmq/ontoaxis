import type { Menu } from './api'

/** 为每个父节点建立子菜单索引，默认保留接口返回顺序。 */
export function groupMenusByParent<T extends Pick<Menu, 'parentId'>>(
    menus: readonly T[]
) {
    const groups = new Map<string | null, T[]>()
    for (const menu of menus) {
        const siblings = groups.get(menu.parentId)
        if (siblings) siblings.push(menu)
        else groups.set(menu.parentId, [menu])
    }
    return groups
}

/** 管理页和工作区使用相同的同级顺序，排序不改动调用方列表。 */
export function groupOrderedMenus(menus: readonly Menu[]) {
    const groups = groupMenusByParent(menus)
    for (const siblings of groups.values()) {
        siblings.sort(
            (a, b) => a.sortOrder - b.sortOrder || a.id.localeCompare(b.id)
        )
    }
    return groups
}
