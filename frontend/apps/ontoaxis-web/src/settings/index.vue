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
            <router-link
                v-for="link in links"
                :key="link.title"
                :to="{ name: link.name, query: link.query }"
                class="ont-settings-card"
                :aria-label="link.title">
                <span class="ont-settings-icon">
                    <ont-icon :name="link.icon" />
                </span>
                <div>
                    <h2>{{ link.title }}</h2>
                    <p>{{ link.description }}</p>
                </div>
                <ont-icon
                    name="ArrowRight"
                    class="ont-settings-arrow" />
            </router-link>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { RouterLink } from 'vue-router'
import { ElAlert } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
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
    padding: 12px 0;
}
h1 {
    font-size: 26px;
    font-weight: 600;
    margin: 0 0 12px;
}
.ont-settings-intro {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    margin-bottom: 30px;
}
.ont-settings-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr));
    gap: 20px;
}
.ont-settings-card {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 26px 22px;
    color: var(--el-text-color-primary);
    border: 1px solid var(--el-border-color-lighter);
    background: var(--el-bg-color);
    border-radius: 6px;
    text-decoration: none;
}
.ont-settings-card:hover {
    border-color: var(--el-color-primary-light-5);
    box-shadow: var(--el-box-shadow-lighter);
}
.ont-settings-card:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-settings-icon {
    display: flex;
    padding: 12px;
    border-radius: 6px;
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    font-size: 24px;
}
h2 {
    margin: 0 0 8px;
    font-size: 15px;
    font-weight: 600;
}
.ont-settings-card p {
    margin: 0;
    color: var(--el-text-color-secondary);
    font-size: 12px;
    line-height: 1.6;
}
.ont-settings-arrow {
    margin-left: auto;
    color: var(--el-text-color-placeholder);
    flex: none;
}
</style>
