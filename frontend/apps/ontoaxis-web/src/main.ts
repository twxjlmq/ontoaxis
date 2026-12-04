import { createApp, h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { RolesPage } from '@ontoaxis/access'
import { MenusPage } from '@ontoaxis/system'
import App from './app.vue'
import 'element-plus/dist/index.css'
const router = createRouter({
    history: createWebHistory(),
    routes: [
        {
            path: '/:pathMatch(.*)*',
            name: 'not-found',
            component: { render: () => h('h2', '页面不存在') },
        },
        { path: '/', component: { render: () => h('span') } },
        { path: '/access/roles', component: RolesPage },
        { path: '/system/menus', component: MenusPage },
    ],
})
createApp(App).use(router).mount('#app')
