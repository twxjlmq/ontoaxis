import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import { openDesigner } from './designer'
import { stripSessionHandoffToken } from './session-handoff-token'
import {
    loadRolesPage,
    loadMenusPage,
    loadTasksPage,
    loadOperationTypesPage,
    loadDictionariesPage,
    loadParametersPage,
    loadDirectoryPage,
    loadAuditLogPage,
    auditPages,
} from '@ontoaxis/basic'
import {
    loadFilesPage,
    loadDataSourcesPage,
    loadRawTablesPage,
} from '@ontoaxis/dataconnection'
import { loadPipelineDesigner, loadPipelinesPage } from '@ontoaxis/pipeline'
import { loadCredentialsPage } from '@ontoaxis/access'

/** 另开知识页，避免丢失原页面正在编辑的内容。 */
function relatedKnowledge(kind: string) {
    return (refId: string, property?: string) => {
        const target = router.resolve({
            name: 'wiki.articles',
            query: { kind: property ? 'PROPERTY' : kind, refId, property },
        })
        openInternalRouteInNewTab(target.href)
    }
}

function openCitation(id: string, release: number, pdfPage?: number) {
    const target = router.resolve({
        name: 'wiki.articles',
        query: { id, release, pdfPage },
    })
    openInternalRouteInNewTab(target.href)
}

stripSessionHandoffToken()

export const router = createRouter({
    history: createWebHistory(),
    routes: [
        ...auditPages.map((view) => ({
            name: `system.${view.category}-logs`,
            path: `/system/${view.category}-logs`,
            component: loadAuditLogPage,
            props: { view },
            meta: {
                title: view.title,
                requiredPermissions: [`system:${view.category}-log:read`],
            },
        })),
        {
            name: 'profile',
            path: '/profile',
            component: () => import('../profile/index.vue'),
            meta: { title: '个人中心', authenticatedOnly: true },
        },
        {
            name: 'profile.tokens',
            path: '/profile/tokens',
            component: loadCredentialsPage,
            meta: { title: '个人访问令牌', authenticatedOnly: true },
        },
        {
            name: 'profile.mcp',
            path: '/profile/mcp-confirmations',
            component: () => import('@ontoaxis/aip/mcp-confirmations'),
            props: (route) => ({
                id: typeof route.query.id === 'string' ? route.query.id : '',
            }),
            meta: {
                title: 'MCP 动作确认',
                requiredPermissions: ['mcp:action:execute'],
            },
        },
        {
            name: 'system.machine-applications',
            path: '/system/machine-applications',
            component: loadCredentialsPage,
            props: { machine: true },
            meta: {
                title: '应用接入管理',
                requiredPermissions: ['system:machine-application:read'],
            },
        },
        {
            name: 'system.directory',
            path: '/system/directory',
            component: loadDirectoryPage,
            meta: {
                title: '用户与组织',
                requiredPermissions: ['system:directory:read'],
            },
        },
        {
            name: 'system.dictionaries',
            path: '/system/dictionaries',
            component: loadDictionariesPage,
            meta: {
                title: '字典管理',
                requiredPermissions: ['system:dictionary:read'],
            },
        },
        {
            name: 'system.llm-providers',
            path: '/system/llm-providers',
            component: () => import('@ontoaxis/aip/providers'),
            meta: {
                title: 'LLM 提供商',
                requiredPermissions: ['system:llm-provider:read'],
            },
        },
        {
            name: 'system.parameters',
            path: '/system/parameters',
            component: loadParametersPage,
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
            component: loadPipelinesPage,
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
            component: loadPipelineDesigner,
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
                onKnowledge: relatedKnowledge('FUNCTION'),
            },
            component: () => import('@ontoaxis/logic/functions'),
            meta: {
                title: '函数',
                requiredPermissions: ['logic:function:read'],
            },
        },
        {
            name: 'logic.designer',
            path: '/logic/functions/design/:id?',
            component: () => import('../logic-designer.vue'),
            meta: {
                title: 'Logic 函数设计器',
                designerList: '/logic/functions',
                requiredPermissions: ['logic:function:read'],
            },
        },
        {
            name: 'object.actions',
            path: '/object/actions',
            props: { onKnowledge: relatedKnowledge('ACTION') },
            component: () => import('@ontoaxis/object/actions'),
            meta: {
                title: '动作类型',
                requiredPermissions: ['object:action:read'],
            },
        },
        {
            name: 'workflow.lineage',
            path: '/workflow-lineage',
            component: () => import('../lineage/workflow-index.vue'),
            meta: {
                title: '工作流血缘',
                requiredPermissions: ['lineage:graph:read'],
            },
        },
        {
            name: 'lineage.graph',
            path: '/lineage',
            component: () => import('../lineage/index.vue'),
            meta: {
                title: '数据血缘',
                requiredPermissions: ['lineage:graph:read'],
            },
        },
        {
            name: 'aip.observability',
            path: '/aip/observability',
            component: () => import('../observability-page.vue'),
            meta: {
                title: 'AIP Observability',
                requiredPermissions: ['aip:observability:read'],
            },
        },
        {
            name: 'aip.logic',
            path: '/aip/logic',
            component: () => import('../aip-chat-page.vue'),
            props: { logic: true },
            meta: {
                title: 'AIP Logic',
                requiredPermissions: ['aip:logic:read'],
            },
        },
        {
            name: 'aip.agents',
            path: '/aip/agents',
            component: () => import('../aip-chat-page.vue'),
            props: { studio: true, onCitation: openCitation },
            meta: {
                title: 'AIP Chatbot Studio',
                requiredPermissions: ['aip:agent:read'],
            },
        },
        {
            name: 'aip.evals',
            path: '/aip/evals',
            component: () => import('../aip-chat-page.vue'),
            props: { evals: true },
            meta: {
                title: 'AIP Evals',
                requiredPermissions: ['aip:agent:read'],
            },
        },
        {
            name: 'aip.chat',
            path: '/aip/chat',
            component: () => import('../aip-chat-page.vue'),
            props: {
                onCitation: openCitation,
            },
            meta: {
                title: '智能助手',
                requiredPermissions: ['aip:chat:read'],
            },
        },
        {
            name: 'wiki.articles',
            path: '/wiki/articles',
            component: () => import('@ontoaxis/wiki/articles'),
            props: {
                async fetchModels(signal: AbortSignal) {
                    const { fetchAipModels } = await import('@ontoaxis/aip')
                    return fetchAipModels(signal)
                },
            },
            meta: {
                title: '知识库',
                requiredPermissions: ['wiki:article:read'],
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
            component: () => import('../automation-page.vue'),
            meta: {
                title: '自动化',
                requiredPermissions: ['automation:rule:read'],
            },
        },
        {
            name: 'automation.designer',
            path: '/automation/rules/design/:id?',
            component: () => import('../automation-page.vue'),
            meta: {
                title: '自动化设计器',
                designerList: '/automation/rules',
                requiredPermissions: ['automation:rule:read'],
            },
        },
        {
            name: 'automation.approvals',
            path: '/automation/approvals',
            component: () => import('@ontoaxis/automation/approvals'),
            meta: {
                title: '审批',
                requiredPermissions: ['object:action:review'],
            },
        },
        {
            name: 'object.links',
            path: '/object/links',
            props: { onKnowledge: relatedKnowledge('LINK') },
            component: () => import('@ontoaxis/object/links'),
            meta: {
                title: '关联类型',
                requiredPermissions: ['object:link:read'],
            },
        },
        {
            name: 'object.explorer',
            path: '/object/explorer',
            component: () => import('@ontoaxis/object/explorer'),
            meta: {
                title: '对象浏览器',
                requiredPermissions: ['object:instance:read'],
            },
        },
        {
            name: 'object.types',
            path: '/object/types',
            component: () => import('@ontoaxis/object/types'),
            props: (route) => ({
                id:
                    typeof route.query.id === 'string' && route.query.id
                        ? route.query.id
                        : undefined,
                datasetId:
                    typeof route.query.datasetId === 'string'
                        ? route.query.datasetId
                        : undefined,
                revision:
                    typeof route.query.revision === 'string'
                        ? Number(route.query.revision)
                        : undefined,
                autoSync: route.query.sync === '1',
                onConsumed: () =>
                    router.replace({
                        name: 'object.types',
                        query:
                            typeof route.query.id === 'string'
                                ? { id: route.query.id }
                                : {},
                    }),
                onAutoSyncConsumed: () =>
                    router.replace({
                        name: 'object.types',
                        query:
                            typeof route.query.id === 'string'
                                ? { id: route.query.id }
                                : {},
                    }),
                onClosed: () => router.replace({ name: 'object.types' }),
                onKnowledge: relatedKnowledge('OBJECT'),
            }),
            meta: {
                title: '对象类型',
                requiredPermissions: ['object:type:read'],
            },
        },
        {
            name: 'dataconnection.data-sources',
            path: '/dataconnection/data-sources',
            component: loadDataSourcesPage,
            meta: {
                title: '数据源管理',
                requiredPermissions: ['dataconnection:data-source:read'],
            },
        },
        {
            name: 'dataconnection.raw-tables',
            path: '/dataconnection/raw-tables',
            component: loadRawTablesPage,
            meta: {
                title: '原始表管理',
                requiredPermissions: ['dataconnection:data-source:read'],
            },
        },
        {
            name: 'dataconnection.files',
            path: '/dataconnection/files',
            component: loadFilesPage,
            meta: {
                title: '文件管理',
                requiredPermissions: ['dataconnection:file:read'],
            },
        },
        {
            name: 'system.tasks',
            path: '/system/tasks',
            component: loadTasksPage,
            meta: {
                title: '任务管理',
                requiredPermissions: ['system:task:read'],
            },
        },
        {
            name: 'system.operation-types',
            path: '/system/operation-types',
            component: loadOperationTypesPage,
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
            component: () => import('../settings/index.vue'),
            // 仅开放只读设置壳；实际管理入口继续按各自功能权限过滤。
            meta: { title: '系统设置', authenticatedOnly: true },
        },
        {
            name: 'system.roles',
            path: '/system/roles',
            component: loadRolesPage,
            meta: {
                title: '角色管理',
                requiredPermissions: ['system:role:read'],
            },
        },
        {
            name: 'system.menus',
            path: '/system/menus',
            component: loadMenusPage,
            props: (route) => ({ recovery: route.query.recovery === 'true' }),
            meta: {
                title: '菜单管理',
                requiredPermissions: ['system:menu:read'],
            },
        },
    ],
})
