import type { Page } from '@playwright/test'

export async function mockWorkspace(page: Page) {
    const state = { allowed: true, writes: [] as Record<string, unknown>[] }
    const menus = [
        {
            id: 'system',
            parentId: null,
            kind: 'DIRECTORY',
            name: '系统管理',
            icon: 'Setting',
            sortOrder: 0,
            enabled: true,
            entryCode: null,
            version: 0,
        },
        {
            id: 'roles',
            parentId: 'system',
            kind: 'ENTRY',
            name: '角色管理',
            icon: 'User',
            sortOrder: 0,
            enabled: true,
            entryCode: 'access.roles',
            version: 0,
        },
        {
            id: 'menus',
            parentId: 'system',
            kind: 'ENTRY',
            name: '菜单管理',
            icon: 'Menu',
            sortOrder: 1,
            enabled: true,
            entryCode: 'system.menus',
            version: 0,
        },
        {
            id: 'business',
            parentId: null,
            kind: 'DIRECTORY',
            name: '业务工作台',
            icon: 'Grid',
            sortOrder: 1,
            enabled: true,
            entryCode: null,
            version: 0,
        },
        {
            id: 'business-settings',
            parentId: 'business',
            kind: 'ENTRY',
            name: '业务设置',
            icon: 'Tools',
            sortOrder: 0,
            enabled: true,
            entryCode: 'system.menus',
            version: 0,
        },
    ]
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            let data: unknown
            if (path === '/api/session/current')
                data = {
                    subject: 'operator',
                    username: 'operator',
                    displayName: 'OntoAxis Admin',
                    administrator: true,
                }
            else if (path === '/api/access/current-permission/list')
                data = state.allowed
                    ? ['system:authorization:manage', 'system:menu:manage']
                    : []
            else if (path === '/api/system/navigation/list')
                data = state.allowed ? menus : []
            else if (path === '/api/session/csrf')
                data = {
                    token: 'fresh',
                    headerName: 'X-CSRF-TOKEN',
                    parameterName: '_csrf',
                }
            else if (path === '/api/system/menu/create') {
                const body = route.request().postDataJSON()
                state.writes.push(body)
                const created = {
                    ...body,
                    id: `created-${state.writes.length}`,
                    version: 0,
                }
                menus.push(created)
                data = created
            } else if (path === '/api/system/menu/list') data = menus
            else if (path === '/api/system/entry/list')
                data = [
                    {
                        entryCode: 'access.roles',
                        name: '角色管理',
                        icon: 'User',
                        requiredPermissions: ['system:authorization:manage'],
                    },
                    {
                        entryCode: 'system.menus',
                        name: '菜单管理',
                        icon: 'Setting',
                        requiredPermissions: ['system:menu:manage'],
                    },
                ]
            else if (path === '/api/access/role/list')
                data = { items: [], total: 0, page: 1, pageSize: 20 }
            else {
                await route.fulfill({
                    status: 404,
                    json: { code: 404, msg: 'unknown endpoint' },
                })
                return
            }
            await route.fulfill({ json: { code: 200, msg: '成功', data } })
        }
    )
    return state
}
