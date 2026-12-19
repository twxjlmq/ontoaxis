import type { BrowserContext, Page } from '@playwright/test'
import {
    configuredMenus,
    mockWorkspace,
    managementNavigation,
} from './workspace'
export async function configurationWorkspace(
    page: Page | BrowserContext,
    readOnly = false,
    withActions = false,
    withSets = false
) {
    await mockWorkspace(page)
    await page.route('**/api/dataconnection/file-folder/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [] } })
    )
    const pages = [
        ...['login', 'security', 'operation'].map((category) => ({
            application: 'system',
            resource: category + '-log',
            path: category + '-logs',
            name: category,
            icon: 'lucide:logs',
            actions: [],
        })),
        {
            application: 'dataconnection',
            resource: 'file',
            path: 'files',
            name: '文件管理',
            icon: 'lucide:folder-open',
            actions: ['create', 'update', 'export', 'delete'],
        },
        {
            resource: 'llm-provider',
            path: 'llm-providers',
            name: 'LLM 提供商',
            icon: 'lucide:bot',
            actions: ['create', 'update', 'delete', 'execute'],
        },
        {
            application: 'dataconnection',
            resource: 'data-source',
            path: 'data-sources',
            name: '数据源管理',
            icon: 'lucide:database',
            actions: ['create', 'update', 'delete', 'execute'],
        },
        {
            application: 'dataconnection',
            resource: 'data-source',
            path: 'raw-tables',
            name: '原始表管理',
            icon: 'lucide:table-2',
            actions: ['update', 'delete', 'execute'],
        },
        {
            application: 'pipeline',
            resource: 'flow',
            path: 'flows',
            name: 'Pipeline Builder',
            icon: 'lucide:workflow',
            actions: ['create', 'update', 'delete', 'publish', 'execute'],
        },
        {
            application: 'dataset',
            resource: 'definition',
            path: 'definitions',
            name: '数据集',
            icon: 'lucide:layers',
            actions: ['create', 'publish', 'delete', 'execute', 'export'],
        },
        {
            application: 'object',
            resource: 'link',
            path: 'links',
            name: '关联类型',
            icon: 'lucide:link',
            actions: [
                'create',
                'update',
                'delete',
                'execute',
                'unlink',
                'read',
                'rebuild',
                'save_view',
                'delete_view',
            ],
        },
        {
            application: 'object',
            resource: 'instance',
            path: 'explorer',
            name: '对象浏览器',
            icon: 'lucide:search',
            actions: ['execute'],
        },
        {
            application: 'object',
            resource: 'type',
            path: 'types',
            name: '对象类型',
            icon: 'lucide:boxes',
            actions: ['create', 'update', 'execute', 'delete'],
        },
        {
            resource: 'task',
            path: 'tasks',
            name: '任务管理',
            icon: 'lucide:list-checks',
            actions: ['create', 'update'],
        },
        {
            resource: 'machine-application',
            path: 'machine-applications',
            name: '应用接入管理',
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
            application: 'logic',
            resource: 'function',
            path: 'functions',
            name: '函数',
            icon: 'lucide:square-function',
            actions: ['create', 'update', 'delete', 'publish', 'execute'],
        },
        {
            application: 'workshop',
            resource: 'app',
            path: 'apps',
            name: '业务应用',
            icon: 'lucide:panels-top-left',
            actions: ['create', 'update', 'delete', 'publish', 'execute'],
        },
        {
            application: 'automation',
            resource: 'rule',
            path: 'rules',
            name: '自动化',
            icon: 'lucide:workflow',
            actions: ['create', 'update', 'delete', 'publish', 'execute'],
        },
        {
            resource: 'parameter',
            path: 'parameters',
            name: '系统参数',
            icon: 'lucide:sliders-horizontal',
            actions: ['update'],
        },
    ].map(
        (
            { application = 'system', resource, path, name, icon, actions },
            i
        ) => ({
            id: path,
            parentId: ['pipeline', 'dataset'].includes(application)
                ? 'build'
                : application,
            menuType: 'PAGE',
            name,
            icon,
            enabled: true,
            sortOrder: i,
            routePath: '/' + application + '/' + path,
            accessPermissionCode: application + ':' + resource + ':read',
            operations: actions.map((action, index) => ({
                operationTypeId: action,
                operationCode: action,
                name: action,
                enabled: true,
                sortOrder: index,
                permissionCode:
                    resource === 'app' && action === 'execute'
                        ? 'workshop:app:run'
                        : resource === 'instance'
                          ? 'object:sync:execute'
                          : resource === 'link' && action === 'read'
                            ? 'object:graph:read'
                            : resource === 'link' && action === 'rebuild'
                              ? 'object:graph:execute'
                              : resource === 'link' && action === 'save_view'
                                ? 'object:graph:create'
                                : resource === 'link' &&
                                    action === 'delete_view'
                                  ? 'object:graph:delete'
                                  : application + ':' + resource + ':' + action,
            })),
        })
    )
    if (withSets) {
        const explorer = pages.find((p) => p.routePath === '/object/explorer')
        const actions = readOnly
            ? ['browse']
            : ['browse', 'create', 'update', 'delete']
        explorer?.operations.push(
            ...actions.map((code, index) => ({
                operationTypeId: code,
                operationCode: code,
                name: code,
                enabled: true,
                sortOrder: index + 1,
                permissionCode:
                    'object:set:' + (code === 'browse' ? 'read' : code),
            }))
        )
    }
    if (withActions) {
        pages.push(
            {
                id: 'actions',
                parentId: 'object',
                menuType: 'PAGE',
                name: '动作类型',
                icon: 'lucide:zap',
                enabled: true,
                sortOrder: 30,
                routePath: '/object/actions',
                accessPermissionCode: 'object:action:read',
                operations: ['create', 'update', 'delete', 'execute'].map(
                    (name, sortOrder) => ({
                        operationTypeId: name,
                        operationCode: name,
                        name,
                        enabled: true,
                        sortOrder,
                        permissionCode: 'object:action:' + name,
                    })
                ),
            },
            {
                id: 'approvals',
                parentId: 'object',
                menuType: 'PAGE',
                name: '审批',
                icon: 'lucide:inbox',
                enabled: true,
                sortOrder: 31,
                routePath: '/automation/approvals',
                accessPermissionCode: 'object:action:review',
                operations: [],
            }
        )
    }
    const capabilities = pages.flatMap((row) => [
        row.accessPermissionCode,
        ...(readOnly ? [] : row.operations.map((op) => op.permissionCode)),
    ])
    capabilities.push('object:sync:read')
    if (withSets && readOnly) capabilities.push('object:set:read')
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: capabilities } })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [
                    (managementNavigation as unknown[])[0],
                    configuredMenus({
                        id: 'dataconnection',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '数据接入',
                        icon: 'lucide:cable',
                        sortOrder: 200,
                        enabled: true,
                    }),
                    configuredMenus({
                        id: 'build',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '数据加工',
                        icon: 'lucide:workflow',
                        sortOrder: 210,
                        enabled: true,
                    }),
                    configuredMenus({
                        id: 'object',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '本体管理',
                        icon: 'lucide:network',
                        sortOrder: 220,
                        enabled: true,
                    }),
                    configuredMenus({
                        id: 'logic',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: 'Logic',
                        icon: 'lucide:square-function',
                        sortOrder: 230,
                        enabled: true,
                    }),
                    configuredMenus({
                        id: 'automation',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: 'Automate',
                        icon: 'lucide:workflow',
                        sortOrder: 240,
                        enabled: true,
                    }),
                    configuredMenus({
                        id: 'workshop',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: 'Workshop',
                        icon: 'lucide:panels-top-left',
                        sortOrder: 250,
                        enabled: true,
                    }),
                    ...pages,
                ],
            },
        })
    )
}
