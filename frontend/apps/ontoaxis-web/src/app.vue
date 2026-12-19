<template>
    <el-config-provider
        :locale="zhCn"
        :card="{ shadow: 'never' }">
        <login-page
            :before-workspace="restoreLoginPage"
            @before-login="rememberLoginPage">
            <template #toolbar><theme-switcher /></template>
            <template #authenticated="{ currentUser }">
                <workspace-page :current-user="currentUser" />
            </template>
        </login-page>
    </el-config-provider>
</template>
<script lang="ts" setup>
import { defineAsyncComponent } from 'vue'
import { useDark } from '@vueuse/core'
import { LoginPage } from '@ontoaxis/access'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { rememberLoginPage, restoreLoginPage } from './router/login-return'
import ThemeSwitcher from './theme/theme-switcher.vue'
import { useThemePreference } from './theme/use-theme-preference'

const WorkspacePage = defineAsyncComponent(() => import('./workspace-page.vue'))

useDark({ storageRef: useThemePreference() })
</script>
