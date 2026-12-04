<template>
    <section class="ont-workspace">
        <header>
            <el-tag
                v-if="currentUser.administrator"
                type="success"
                >系统管理员</el-tag
            >
            <h2>你好，{{ currentUser.displayName || currentUser.username }}</h2>
            <el-button
                :loading="loading"
                @click="refresh"
                >刷新权限与菜单</el-button
            ><el-button @click="logout">退出登录</el-button>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <p
            v-if="loading"
            role="status"
        >
            正在加载工作台…
        </p>
        <template v-else>
            <nav aria-label="工作台导航">
                <router-link to="/">工作台</router-link
                ><navigation-tree :menus="navigation" />
            </nav>
            <nav aria-label="管理工具">
                <span>管理工具：</span
                ><router-link
                    v-if="canRoles"
                    to="/access/roles"
                    >角色管理</router-link
                ><router-link
                    v-if="canMenus"
                    to="/system/menus"
                    >菜单管理</router-link
                >
            </nav>
            <router-view
                v-if="allowed && !error"
                @capabilities-changed="refresh"
                @navigation-changed="refresh"
            />
            <el-empty
                v-else-if="!allowed && !error"
                description="没有此页面的访问权限"
            />
            <p v-if="route.path === '/' && !error">
                请选择导航进入业务页面。没有可见菜单时，可使用具备权限的管理工具。
            </p>
        </template>
    </section>
</template>
<script lang="ts" setup>
import NavigationTree from './navigation-tree.vue'
import { computed, ref, onMounted, onUnmounted, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { ElButton, ElAlert, ElEmpty, ElTag } from 'element-plus'
import type { components } from '@ontoaxis/contract/session'
import { fetchCapabilities } from '@ontoaxis/access'
import { fetchNavigation } from '@ontoaxis/system'
import { failureMessage, submitLogout } from '@ontoaxis/kernel'
defineProps<{ currentUser: components['schemas']['CurrentUser'] }>()
const route = useRoute(),
    capabilities = ref<string[]>([]),
    navigation = ref<Awaited<ReturnType<typeof fetchNavigation>>>([]),
    loading = ref(true),
    error = ref('')
const canRoles = computed(() =>
    capabilities.value.includes('system:authorization:manage')
)
const canMenus = computed(() =>
    capabilities.value.includes('system:menu:manage')
)
const allowed = computed(
    () =>
        route.path === '/' ||
        route.name === 'not-found' ||
        (route.path === '/access/roles' && canRoles.value) ||
        (route.path === '/system/menus' && canMenus.value)
)
let sequence = 0
let pendingRefreshes = 0
async function refresh() {
    const current = ++sequence
    pendingRefreshes++
    loading.value = true
    error.value = ''
    capabilities.value = []
    navigation.value = []
    try {
        const [codes, menus] = await Promise.allSettled([
            fetchCapabilities(),
            fetchNavigation(true),
        ])
        if (current !== sequence) return
        if (codes.status === 'rejected') throw codes.reason
        if (menus.status === 'rejected') throw menus.reason
        capabilities.value = codes.value
        navigation.value = menus.value
    } catch (e) {
        if (current === sequence) error.value = failureMessage(e)
    } finally {
        pendingRefreshes--
        if (current === sequence) loading.value = false
    }
}
function invalid(event: Event) {
    if (!(event instanceof CustomEvent)) return
    capabilities.value = []
    navigation.value = []
    if (event.detail === 403 && pendingRefreshes === 0) void refresh()
}
async function logout() {
    try {
        await submitLogout()
    } catch (e) {
        error.value = failureMessage(e)
    }
}
watch(() => route.path, refresh)
onMounted(() => {
    refresh()
    window.addEventListener('ont-session-invalid', invalid)
})
onUnmounted(() => {
    sequence++
    window.removeEventListener('ont-session-invalid', invalid)
})
</script>
<style scoped>
header,
nav {
    display: flex;
    align-items: center;
    gap: 16px;
    flex-wrap: wrap;
    margin-bottom: 20px;
}
nav a {
    color: var(--el-color-primary);
}
.ont-workspace {
    min-width: 0;
    overflow-x: auto;
}
@media (max-width: 600px) {
    header {
        align-items: flex-start;
        flex-direction: column;
    }
}
</style>
