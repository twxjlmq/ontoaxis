import type { Page } from '@playwright/test'
import { mockWorkspace, managementNavigation } from './workspace'
export async function configurationWorkspace(page: Page, readOnly = false) {
    await mockWorkspace(page)
    const pages = [
        ...['login', 'security', 'operation'].map((category) => ({
            resource: category + '-log',
            path: category + '-logs',
            name: category,
            icon: 'lucide:logs',
            actions: [],
        })),
        {
            resource: 'machine-application',
            path: 'machine-applications',
            name: '机器应用',
            icon: 'lucide:blocks',
            actions: ['create', 'update'],
        },
        {
            resource: 'directory',
            path: 'directory',
            name: '用户与组织',
            icon: 'lucide:users',
            actions: ['update'],
        },
        {
            resource: 'dictionary',
            path: 'dictionaries',
            name: '字典管理',
            icon: 'lucide:book-open',
            actions: ['create', 'update', 'delete'],
        },
        {
            resource: 'parameter',
            path: 'parameters',
            name: '系统参数',
            icon: 'lucide:sliders-horizontal',
            actions: ['update'],
        },
    ].map(({ resource, path, name, icon, actions }, i) => ({
        id: path,
        parentId: 'system',
        menuType: 'PAGE',
        name,
        icon,
        enabled: true,
        entryCode: 'system.' + path,
        sortOrder: i,
        version: 0,
        routePath: '/system/' + path,
        accessPermissionCode: 'system:' + resource + ':read',
        operations: actions.map((action, index) => ({
            operationTypeId: action,
            operationCode: action,
            name: action,
            enabled: true,
            sortOrder: index,
            permissionCode: 'system:' + resource + ':' + action,
        })),
    }))
    const capabilities = pages.flatMap((row) => [
        row.accessPermissionCode,
        ...(readOnly ? [] : row.operations.map((op) => op.permissionCode)),
    ])
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: capabilities } })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [(managementNavigation as unknown[])[0], ...pages],
            },
        })
    )
}
