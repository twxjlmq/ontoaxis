<template>
    <el-config-provider :locale="zhCn">
        <login-page>
            <template #authenticated="{ currentUser }">
                <workspace-page :current-user="currentUser" />
            </template>
        </login-page>
    </el-config-provider>
</template>
<script lang="ts" setup>
import { LoginPage } from '@ontoaxis/access'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import WorkspacePage from './workspace-page.vue'
</script>
