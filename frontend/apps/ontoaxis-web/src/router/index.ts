import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { RolesPage } from '@ontoaxis/access'
import { MenusPage } from '@ontoaxis/system'
import SystemSettingsPage from '../settings/index.vue'

/** 页面只在此处配置路由；name 同时作为菜单引用的稳定入口编码。 */
export const router = createRouter({
    history: createWebHistory(),
    routes: [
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
            name: 'access.roles',
            path: '/access/roles',
            component: RolesPage,
            meta: {
                title: '角色管理',
                requiredPermissions: ['system:authorization:manage'],
            },
        },
        {
            name: 'system.menus',
            path: '/system/menus',
            component: MenusPage,
            meta: {
                title: '菜单管理',
                requiredPermissions: ['system:menu:manage'],
            },
        },
    ],
})
