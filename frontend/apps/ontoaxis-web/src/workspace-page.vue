<template>
    <section class="ont-workspace">
        <application-rail
            v-if="!designerList"
            :applications="applications"
            :active-id="activeApplication?.menu.id"
            :is-home="route.path === '/'"
            :account-name="accountName"
            :is-settings="route.name === 'system.settings'" />
        <div class="ont-workspace-main">
            <header
                v-if="!designerList"
                class="ont-workspace-header">
                <el-button
                    v-if="activeApplication"
                    class="ont-mobile-menu"
                    text
                    aria-label="展开应用菜单"
                    @click="menuOpen = true">
                    <ont-icon name="lucide:panel-left" />
                </el-button>
                <div class="ont-workspace-title">
                    <span>OntoAxis</span>
                    <template v-if="route.path !== '/'">
                        <ont-icon name="lucide:chevron-right" />
                        <span class="ont-page-title">{{ pageTitle }}</span>
                    </template>
                </div>
                <el-input
                    v-if="route.path === '/' || activeApplication"
                    v-model="search"
                    class="ont-header-search"
                    clearable
                    :aria-label="
                        activeApplication ? '搜索应用内页面' : '搜索应用'
                    "
                    :placeholder="
                        activeApplication ? '搜索应用内页面…' : '搜索应用…'
                    ">
                    <template #prefix>
                        <ont-icon name="lucide:search" />
                    </template>
                </el-input>
                <div class="ont-header-actions">
                    <theme-switcher />
                    <notification-center
                        @open-tokens="
                            $router.push({ name: 'profile.tokens' })
                        " />
                    <router-link
                        class="ont-settings-entry"
                        :to="{ name: 'system.settings' }"
                        aria-label="打开系统设置">
                        <ont-icon
                            class="ont-toolbar-icon"
                            name="lucide:settings-2" />
                        <span class="ont-settings-label">系统设置</span>
                    </router-link>
                    <el-button
                        class="ont-toolbar-button"
                        text
                        :loading="loading"
                        aria-label="刷新权限与菜单"
                        @click="refresh">
                        <template #icon>
                            <ont-icon name="lucide:refresh-cw" />
                        </template>
                        <span class="ont-action-label">刷新</span>
                    </el-button>
                    <account-menu
                        :account-name="accountName"
                        :username="currentUser.username"
                        :administrator="currentUser.administrator"
                        :loading="loggingOut"
                        @logout="logout" />
                </div>
            </header>
            <div class="ont-workspace-body">
                <aside
                    v-if="!designerList && activeApplication"
                    class="ont-application-sidebar"
                    aria-label="当前应用菜单">
                    <div class="ont-sidebar-heading">
                        <ont-icon :name="activeApplication.menu.icon" />
                        <strong>{{ activeApplication.menu.name }}</strong>
                    </div>
                    <nav aria-label="工作台导航">
                        <navigation-tree
                            :menus="visibleMenus"
                            :parent-id="activeApplication.menu.id"
                            :application-id="activeApplication.menu.id" />
                    </nav>
                    <el-empty
                        v-if="visibleMenus.length <= 1"
                        description="没有匹配的页面"
                        :image-size="64" />
                </aside>
                <main
                    :class="
                        designerList
                            ? 'ont-designer-content'
                            : 'ont-workspace-content'
                    ">
                    <el-alert
                        v-if="error"
                        :title="error"
                        type="error"
                        :closable="false"
                        show-icon>
                        <el-button
                            v-if="designerList"
                            @click="refresh">
                            重试
                        </el-button>
                    </el-alert>
                    <div
                        v-if="loading"
                        class="ont-workspace-loading"
                        role="status">
                        正在加载工作台…
                    </div>
                    <template v-else-if="!error">
                        <application-home
                            v-if="route.path === '/'"
                            :applications="visibleApplications"
                            :has-search="!!search.trim()"
                            :account-name="accountName"
                            :recovery-links="
                                recoveryLinks.filter(
                                    (link) => !('query' in link)
                                )
                            " />
                        <template v-else>
                            <designer-page
                                v-if="designerList && allowed"
                                :list-path="designerList" />
                            <router-view
                                v-else-if="allowed"
                                v-slot="{ Component }">
                                <component
                                    :is="Component"
                                    v-bind="pageProps"
                                    @capabilities-changed="refresh"
                                    @navigation-changed="refresh" />
                            </router-view>
                            <el-empty
                                v-else
                                description="没有此页面的访问权限" />
                        </template>
                    </template>
                </main>
            </div>
        </div>
        <el-drawer
            v-model="menuOpen"
            title="应用菜单"
            :close-on-click-modal="false"
            direction="ltr"
            size="280px">
            <template v-if="activeApplication">
                <el-input
                    v-model="search"
                    placeholder="搜索应用内页面…"
                    clearable
                    aria-label="筛选应用菜单" />
                <nav
                    aria-label="移动端应用菜单"
                    class="ont-drawer-navigation"
                    @click="menuOpen = false">
                    <navigation-tree
                        :menus="visibleMenus"
                        :parent-id="activeApplication.menu.id"
                        :application-id="activeApplication.menu.id" />
                </nav>
            </template>
        </el-drawer>
    </section>
</template>
<script lang="ts" setup>
import { provideMcpResources } from './profile/mcp-resources'
import DesignerPage from './designer-page.vue'
import { computed } from 'vue'
import { getIdentityDisplayName } from '@ontoaxis/web'
import NotificationCenter from '@ontoaxis/basic/notification'
import { RouterView, RouterLink } from 'vue-router'
import { ElButton, ElInput, ElAlert, ElEmpty, ElDrawer } from 'element-plus'
import {
    OntIcon,
    providePermissions,
    provideMenuOperations,
} from '@ontoaxis/ui'
import type { components } from '@ontoaxis/contract/session'
import NavigationTree from './navigation-tree.vue'
import ApplicationRail from './layout/application-rail.vue'
import ApplicationHome from './layout/application-home.vue'
import AccountMenu from './layout/account-menu.vue'
import ThemeSwitcher from './theme/theme-switcher.vue'
import { useWorkspace } from './layout/use-workspace'
import { useWorkflowShortcut } from './lineage/use-workflow-shortcut'
const props = defineProps<{
    currentUser: components['schemas']['CurrentUserView']
}>()
const accountName = computed(() => getIdentityDisplayName(props.currentUser))
const {
    permissions,
    operationBindings,
    route,
    pageTitle,
    loading,
    loggingOut,
    error,
    search,
    menuOpen,
    applications,
    activeApplication,
    visibleMenus,
    visibleApplications,
    recoveryLinks,
    allowed,
    refresh,
    logout,
} = useWorkspace()
useWorkflowShortcut(
    permissions,
    () => allowed.value && !loading.value && !error.value && !loggingOut.value
)
const designerList = computed(() =>
    typeof route.meta.designerList === 'string' ? route.meta.designerList : ''
)
const pageProps = computed(() => {
    switch (route.name) {
        case 'system.settings':
            return { links: recoveryLinks.value }
        case 'profile':
            return { currentUser: props.currentUser }
        case 'system.machine-applications':
        case 'system.directory':
            return { administrator: props.currentUser.administrator }
        default:
            return {}
    }
})
providePermissions(permissions)
provideMcpResources()
provideMenuOperations(operationBindings)
</script>
<style scoped src="./layout/workspace-shell.css"></style>
