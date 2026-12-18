import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { openDesigner } from './designer'
import {
    RolesPage,
    MenusPage,
    TasksPage,
    OperationTypesPage,
    DictionariesPage,
    ParametersPage,
    DirectoryPage,
    AuditLogPage,
    auditPages,
} from '@ontoaxis/basic'
import {
    FilesPage,
    DataSourcesPage,
    RawTablesPage,
} from '@ontoaxis/dataconnection'
import { CredentialsPage } from '@ontoaxis/access'
import ProfilePage from '../profile/index.vue'
import SystemSettingsPage from '../settings/index.vue'

/** 实际页面只在此处配置路由；菜单通过管理员填写的routePath引用。 */
export const router = createRouter({
    history: createWebHistory(),
    routes: [
        ...auditPages.map((view) => ({
            name: `system.${view.category}-logs`,
            path: `/system/${view.category}-logs`,
            component: AuditLogPage,
            props: { view },
            meta: {
                title: view.title,
                requiredPermissions: [`system:${view.category}-log:read`],
            },
        })),
        {
            name: 'profile',
            path: '/profile',
            component: ProfilePage,
            meta: { title: '个人中心', authenticatedOnly: true },
        },
        {
            name: 'profile.tokens',
            path: '/profile/tokens',
            component: CredentialsPage,
            meta: { title: '个人访问令牌', authenticatedOnly: true },
        },
        {
            name: 'system.machine-applications',
            path: '/system/machine-applications',
            component: CredentialsPage,
            props: { machine: true },
            meta: {
                title: '应用接入管理',
                requiredPermissions: ['system:machine-application:read'],
            },
        },
        {
            name: 'system.directory',
            path: '/system/directory',
            component: DirectoryPage,
            meta: {
                title: '用户与组织',
                requiredPermissions: ['system:directory:read'],
            },
        },
        {
            name: 'system.dictionaries',
            path: '/system/dictionaries',
            component: DictionariesPage,
            meta: {
                title: '字典管理',
                requiredPermissions: ['system:dictionary:read'],
            },
        },
        {
            name: 'system.llm-providers',
            path: '/system/llm-providers',
            component: () =>
                import('@ontoaxis/aip').then((m) => m.LlmProvidersPage),
            meta: {
                title: 'LLM 提供商',
                requiredPermissions: ['system:llm-provider:read'],
            },
        },
        {
            name: 'system.parameters',
            path: '/system/parameters',
            component: ParametersPage,
            meta: {
                title: '系统参数',
                requiredPermissions: ['system:parameter:read'],
            },
        },
        {
            name: 'pipeline.flows',
            path: '/pipeline/flows',
            props: {
                onDesign: (id?: string) =>
                    openDesigner(router, 'pipeline.designer', id),
            },
            component: () =>
                import('@ontoaxis/pipeline').then((m) => m.PipelinesPage),
            beforeEnter: (to) => {
                const id = to.query.flowId
                if (typeof id === 'string' && id)
                    return { name: 'pipeline.designer', params: { id } }
            },
            meta: {
                title: 'Pipeline Builder',
                requiredPermissions: ['pipeline:flow:read'],
            },
        },
        {
            name: 'pipeline.designer',
            path: '/pipeline/flows/design/:id?',
            component: () =>
                import('@ontoaxis/pipeline').then((m) => m.PipelineDesigner),
            props: {
                onDataset: (datasetId: string) =>
                    router.push({
                        name: 'dataset.definitions',
                        query: { datasetId },
                    }),
            },
            meta: {
                title: 'Pipeline 设计器',
                designerList: '/pipeline/flows',
                requiredPermissions: ['pipeline:flow:read'],
            },
        },
        {
            name: 'dataset.definitions',
            path: '/dataset/definitions',
            component: () =>
                import('@ontoaxis/dataset').then((m) => m.DatasetsPage),
            props: (route) => ({
                datasetId:
                    typeof route.query.datasetId === 'string'
                        ? route.query.datasetId
                        : undefined,
                onPipeline: (flowId?: string) =>
                    flowId
                        ? openDesigner(router, 'pipeline.designer', flowId)
                        : router.push({ name: 'pipeline.flows' }),
                onConsumed: () =>
                    router.replace({ name: 'dataset.definitions' }),
                onObjectType: (datasetId: string, revision: number) =>
                    router.push({
                        name: 'object.types',
                        query: { datasetId, revision },
                    }),
            }),
            meta: {
                title: '数据集',
                requiredPermissions: ['dataset:definition:read'],
            },
        },
        {
            name: 'logic.functions',
            path: '/logic/functions',
            props: {
                onDesign: (id?: string) =>
                    openDesigner(router, 'logic.designer', id),
            },
            component: () =>
                import('@ontoaxis/logic').then((m) => m.FunctionsPage),
            meta: {
                title: '函数',
                requiredPermissions: ['logic:function:read'],
            },
        },
        {
            name: 'logic.designer',
            path: '/logic/functions/design/:id?',
            component: () =>
                import('@ontoaxis/logic').then((m) => m.FunctionDesigner),
            meta: {
                title: 'Logic 函数设计器',
                designerList: '/logic/functions',
                requiredPermissions: ['logic:function:read'],
            },
        },
        {
            name: 'object.actions',
            path: '/object/actions',
            component: () =>
                import('@ontoaxis/object').then((m) => m.ActionTypesPage),
            meta: {
                title: '动作类型',
                requiredPermissions: ['object:action:read'],
            },
        },
        {
            name: 'workshop.apps',
            path: '/workshop/apps',
            props: {
                onDesign: (id?: string) =>
                    openDesigner(router, 'workshop.designer', id),
            },
            component: () => import('../workshop-page.vue'),
            meta: {
                title: '业务应用',
                requiredPermissions: ['workshop:app:read'],
            },
        },
        {
            name: 'workshop.designer',
            path: '/workshop/apps/design/:id?',
            component: () => import('../workshop-page.vue'),
            meta: {
                title: 'Workshop 设计器',
                designerList: '/workshop/apps',
                requiredPermissions: ['workshop:app:read'],
            },
        },
        {
            name: 'workshop.run',
            path: '/workshop/run/:id',
            component: () => import('../workshop-page.vue'),
            props: (route) => ({ runId: String(route.params.id) }),
            meta: {
                title: '运行应用',
                requiredPermissions: ['workshop:app:run'],
            },
        },
        {
            name: 'automation.rules',
            path: '/automation/rules',
            props: {
                onDesign: (id?: string) =>
                    openDesigner(router, 'automation.designer', id),
            },
            component: () =>
                import('@ontoaxis/automation').then((m) => m.AutomatePage),
            meta: {
                title: '自动化',
                requiredPermissions: ['automation:rule:read'],
            },
        },
        {
            name: 'automation.designer',
            path: '/automation/rules/design/:id?',
            component: () =>
                import('@ontoaxis/automation').then((m) => m.RuleDesigner),
            meta: {
                title: '自动化设计器',
                designerList: '/automation/rules',
                requiredPermissions: ['automation:rule:read'],
            },
        },
        {
            name: 'automation.approvals',
            path: '/automation/approvals',
            component: () =>
                import('@ontoaxis/automation').then((m) => m.ApprovalsPage),
            meta: {
                title: '审批',
                requiredPermissions: ['object:action:review'],
            },
        },
        {
            name: 'object.links',
            path: '/object/links',
            component: () =>
                import('@ontoaxis/object').then((m) => m.LinkTypesPage),
            meta: {
                title: '关联类型',
                requiredPermissions: ['object:link:read'],
            },
        },
        {
            name: 'object.explorer',
            path: '/object/explorer',
            component: () =>
                import('@ontoaxis/object').then((m) => m.ObjectExplorerPage),
            meta: {
                title: '对象浏览器',
                requiredPermissions: ['object:instance:read'],
            },
        },
        {
            name: 'object.types',
            path: '/object/types',
            component: () =>
                import('@ontoaxis/object').then((m) => m.ObjectTypesPage),
            props: (route) => ({
                datasetId:
                    typeof route.query.datasetId === 'string'
                        ? route.query.datasetId
                        : undefined,
                revision:
                    typeof route.query.revision === 'string'
                        ? Number(route.query.revision)
                        : undefined,
                onConsumed: () => router.replace({ name: 'object.types' }),
            }),
            meta: {
                title: '对象类型',
                requiredPermissions: ['object:type:read'],
            },
        },
        {
            name: 'dataconnection.data-sources',
            path: '/dataconnection/data-sources',
            component: DataSourcesPage,
            meta: {
                title: '数据源管理',
                requiredPermissions: ['dataconnection:data-source:read'],
            },
        },
        {
            name: 'dataconnection.raw-tables',
            path: '/dataconnection/raw-tables',
            component: RawTablesPage,
            meta: {
                title: '原始表管理',
                requiredPermissions: ['dataconnection:data-source:read'],
            },
        },
        {
            name: 'dataconnection.files',
            path: '/dataconnection/files',
            component: FilesPage,
            meta: {
                title: '文件管理',
                requiredPermissions: ['dataconnection:file:read'],
            },
        },
        {
            name: 'system.tasks',
            path: '/system/tasks',
            component: TasksPage,
            meta: {
                title: '任务管理',
                requiredPermissions: ['system:task:read'],
            },
        },
        {
            name: 'system.operation-types',
            path: '/system/operation-types',
            component: OperationTypesPage,
            meta: {
                title: '操作类型',
                requiredPermissions: ['system:operation-type:read'],
            },
        },
        {
            path: '/:pathMatch(.*)*',
            name: 'not-found',
            component: { render: () => h('h2', '页面不存在') },
        },
        { path: '/', component: { render: () => h('span') } },
        {
            name: 'system.settings',
            path: '/settings',
            component: SystemSettingsPage,
            // 仅开放只读设置壳；实际管理入口继续按各自功能权限过滤。
            meta: { title: '系统设置', authenticatedOnly: true },
        },
        {
            name: 'system.roles',
            path: '/system/roles',
            component: RolesPage,
            meta: {
                title: '角色管理',
                requiredPermissions: ['system:role:read'],
            },
        },
        {
            name: 'system.menus',
            path: '/system/menus',
            component: MenusPage,
            props: (route) => ({ recovery: route.query.recovery === 'true' }),
            meta: {
                title: '菜单管理',
                requiredPermissions: ['system:menu:read'],
            },
        },
    ],
})
