import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import {
    RolesPage,
    MenusPage,
    OperationTypesPage,
    DictionariesPage,
    ParametersPage,
    DirectoryPage,
    AuditLogPage,
    auditPages,
} from '@ontoaxis/basic'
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
                title: '机器应用',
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
            name: 'system.parameters',
            path: '/system/parameters',
            component: ParametersPage,
            meta: {
                title: '系统参数',
                requiredPermissions: ['system:parameter:read'],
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
