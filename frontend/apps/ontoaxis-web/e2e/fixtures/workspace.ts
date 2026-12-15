import type { Page } from '@playwright/test'

export const managementPermissions = [
    'system:role:read',
    'system:menu:read',
    'system:role:create',
    'system:role:update',
    'system:role:delete',
    'system:role:authorize',
    'system:role:members',
    'system:menu:create',
    'system:menu:update',
    'system:menu:delete',
    'system:operation-type:read',
    'system:operation-type:create',
    'system:operation-type:update',
    'system:operation-type:delete',
]

export const operationTypes = [
    'read',
    'create',
    'update',
    'delete',
    'authorize',
    'members',
].map((code, index) => ({
    id: `type-${code}`,
    code,
    name: code,
    description: '',
    builtin: true,
    enabled: true,
    sortOrder: index,
    version: 0,
}))
export function configuredMenus(value: unknown): unknown {
    if (!Array.isArray(value))
        return value && typeof value === 'object' && 'menuType' in value
            ? (configuredMenus([value]) as unknown[])[0]
            : value
    return value.map((item) => {
        if (!item || typeof item !== 'object' || !('menuType' in item))
            return item
        const menu = item as Record<string, unknown>
        const resource =
            menu.entryCode === 'system.roles'
                ? 'role'
                : menu.entryCode === 'system.menus'
                  ? 'menu'
                  : menu.entryCode === 'system.operation-types'
                    ? 'operation-type'
                    : null
        return {
            ...menu,
            routePath:
                menu.routePath ??
                (resource
                    ? `/system/${resource === 'role' ? 'roles' : resource === 'menu' ? 'menus' : 'operation-types'}`
                    : null),
            accessPermissionCode:
                menu.accessPermissionCode ??
                (resource ? `system:${resource}:read` : null),
            operations: Array.isArray(menu.operations)
                ? menu.operations.map((operation) => ({
                      ...operation,
                      operationCode:
                          operation.operationCode ??
                          operationTypes.find(
                              (type) => type.id === operation.operationTypeId
                          )?.code ??
                          '',
                  }))
                : resource
                  ? [
                        'create',
                        'update',
                        'delete',
                        ...(resource === 'role'
                            ? ['authorize', 'members']
                            : []),
                    ].map((code, index) => ({
                        operationTypeId: `type-${code}`,
                        operationCode: code,
                        name: `${code}`,
                        permissionCode: `system:${resource}:${code}`,
                        enabled: true,
                        sortOrder: index,
                    }))
                  : [],
        }
    })
}
export const managementNavigation = configuredMenus([
    {
        id: 'system',
        parentId: null,
        menuType: 'APPLICATION',
        name: '系统管理',
        icon: 'Setting',
        sortOrder: 0,
        enabled: true,
        entryCode: null,
        version: 0,
    },
    ...['roles', 'menus', 'operation-types'].map((name, index) => ({
        id: name,
        parentId: 'system',
        menuType: 'PAGE',
        name: ['角色管理', '菜单管理', '操作类型'][index],
        icon: 'Menu',
        sortOrder: index,
        enabled: true,
        entryCode: `system.${name}`,
        version: 0,
    })),
])

export async function mockWorkspace(page: Page) {
    const state = { allowed: true, writes: [] as Record<string, unknown>[] }
    const menus = [
        {
            id: 'system',
            parentId: null,
            menuType: 'APPLICATION',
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
            menuType: 'PAGE',
            name: '角色管理',
            icon: 'User',
            sortOrder: 0,
            enabled: true,
            entryCode: 'system.roles',
            version: 0,
        },
        {
            id: 'menus',
            parentId: 'system',
            menuType: 'PAGE',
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
            menuType: 'APPLICATION',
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
            menuType: 'PAGE',
            name: '业务设置',
            icon: 'Tools',
            sortOrder: 0,
            enabled: true,
            entryCode: 'system.operation-types',
            version: 0,
        },
    ]
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            let data: unknown
            if (path === '/api/session/current')
                data = {
                    subject: 'operator',
                    username: 'operator',
                    displayName: 'OntoAxis Admin',
                    administrator: true,
                }
            else if (path === '/api/access/current-permission/list')
                data = state.allowed ? managementPermissions : []
            else if (path === '/api/system/notification/unread-count') data = 0
            else if (path === '/api/system/operation-type/options')
                data = operationTypes
            else if (
                path === '/api/system/permission/list' ||
                path === '/api/system/menu/permission-options'
            )
                data = managementPermissions.map((code) => ({
                    code,
                    name: code,
                    module: 'system',
                }))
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
                        entryCode: 'system.roles',
                        name: '角色管理',
                        icon: 'User',
                        requiredPermissions: ['system:role:read'],
                    },
                    {
                        entryCode: 'system.menus',
                        name: '菜单管理',
                        icon: 'Setting',
                        requiredPermissions: ['system:menu:read'],
                    },
                ]
            else if (path === '/api/system/role/list')
                data = { items: [], total: 0, page: 1, pageSize: 20 }
            else {
                await route.fulfill({
                    status: 404,
                    json: { code: 404, msg: 'unknown endpoint' },
                })
                return
            }
            await route.fulfill({
                json: { code: 200, msg: '成功', data: configuredMenus(data) },
            })
        }
    )
    return state
}
