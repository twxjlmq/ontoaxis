import { groupOrderedMenus } from '@ontoaxis/basic'
import type { RouteLocationRaw, Router } from 'vue-router'
import type { components } from '@ontoaxis/contract/management'

export type NavigationMenu = components['schemas']['MenuVO']
export interface WorkspaceApplication {
    menu: NavigationMenu
    pages: NavigationMenu[]
    target: RouteLocationRaw
}

/** 只对服务端已过滤的导航构建应用；未知路由、断开的父链及空应用不生成入口。 */
export function buildApplications(
    menus: NavigationMenu[],
    router: Router
): WorkspaceApplication[] {
    const groups = groupOrderedMenus(menus.filter((menu) => menu.enabled))
    function pages(parentId: string, seen: Set<string>): NavigationMenu[] {
        if (seen.size >= 8 || seen.has(parentId)) return []
        const visited = new Set([...seen, parentId])
        const entries: NavigationMenu[] = []
        for (const menu of groups.get(parentId) ?? []) {
            if (menu.menuType === 'DIRECTORY') {
                entries.push(...pages(menu.id, visited))
            } else if (menu.menuType === 'PAGE' && menu.routePath) {
                const route = router.resolve(menu.routePath)
                if (route.name !== 'not-found' && route.matched.length)
                    entries.push(menu)
            }
        }
        return entries
    }

    const applications: WorkspaceApplication[] = []
    for (const menu of groups.get(null) ?? []) {
        if (menu.menuType !== 'APPLICATION') continue
        const entries = pages(menu.id, new Set())
        if (entries.length) {
            applications.push({
                menu,
                pages: entries,
                target: pageTarget(entries[0], menu.id),
            })
        }
    }
    return applications
}

/** 应用标识只是界面上下文；页面权限仍由可信能力和服务端独立检查。 */
export function pageTarget(
    menu: NavigationMenu,
    applicationId: string
): RouteLocationRaw {
    return {
        path: menu.routePath || '/',
        query: { application: applicationId },
    }
}

/** 搜索保留命中页面的祖先分组，不依靠树层级绕过路由或权限检查。 */
export function filterApplicationMenus(
    menus: NavigationMenu[],
    application: WorkspaceApplication | undefined,
    search: string
): NavigationMenu[] {
    if (!application) return []
    const term = search.trim().toLocaleLowerCase()
    const pages = application.pages.filter(
        (menu) => !term || menu.name.toLocaleLowerCase().includes(term)
    )
    const menusById = new Map(menus.map((menu) => [menu.id, menu]))
    const visible = new Set([application.menu.id])
    for (const page of pages) {
        let cursor: NavigationMenu | undefined = page
        const seen = new Set<string>()
        while (cursor && !seen.has(cursor.id) && seen.size < 8) {
            visible.add(cursor.id)
            seen.add(cursor.id)
            cursor =
                cursor.parentId === null
                    ? undefined
                    : menusById.get(cursor.parentId)
        }
    }
    return menus.filter((menu) => visible.has(menu.id))
}
