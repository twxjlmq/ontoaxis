<template>
    <section class="ont-settings-page">
        <h1>系统设置</h1>
        <p class="ont-settings-intro">配置应用导航、管理角色与访问权限。</p>
        <el-alert
            v-if="!links.length"
            title="当前账号暂无系统管理权限，请联系管理员授权。"
            type="info"
            :closable="false"
            show-icon />
        <div
            v-else
            class="ont-settings-grid">
            <navigation-card
                v-for="link in links"
                :key="link.title"
                :to="{ name: link.name, query: link.query }"
                :icon="link.icon"
                :description="link.description"
                :aria-label="link.title">
                <h2>{{ link.title }}</h2>
            </navigation-card>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { ElAlert } from 'element-plus'
import NavigationCard from '../layout/navigation-card.vue'
defineOptions({ name: 'OntSystemSettingsPage' })
defineProps<{
    links: {
        name: string
        title: string
        icon: string
        description?: string
        query?: Record<string, string>
    }[]
}>()
</script>
<style scoped>
.ont-settings-page {
    max-width: 1040px;
    margin: 0 auto;
}
h1 {
    font-size: var(--el-font-size-extra-large);
    font-weight: 600;
    margin: 0 0 12px;
}
.ont-settings-intro {
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-secondary);
    margin-bottom: 30px;
}
.ont-settings-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 360px), 1fr));
    gap: 16px;
}
h2 {
    margin: 0;
    font-size: var(--el-font-size-medium);
    font-weight: 600;
}
</style>
