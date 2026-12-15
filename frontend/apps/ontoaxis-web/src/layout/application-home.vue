<template>
    <section class="ont-home">
        <div class="ont-home-intro ont-wallpaper">
            <h1>工作空间</h1>
            <h2>你好，{{ accountName }}</h2>
        </div>
        <div class="ont-section-heading">
            <h3>可用应用</h3>
            <span>{{ applications.length }} 个应用</span>
        </div>
        <div
            v-if="applications.length"
            class="ont-application-grid">
            <navigation-card
                v-for="application in applications"
                :key="application.menu.id"
                :to="application.target"
                :icon="application.menu.icon"
                :description="`${application.pages.length} 个可访问页面`">
                <h3>{{ application.menu.name }}</h3>
            </navigation-card>
        </div>
        <el-empty
            v-else
            :description="
                hasSearch
                    ? '没有匹配的应用，请尝试其他名称。'
                    : '暂无可用应用，请联系管理员配置菜单或授权。'
            " />
        <div
            v-if="recoveryLinks.length"
            class="ont-home-tools">
            <h3>管理快捷入口</h3>
            <div>
                <el-button
                    v-for="link in recoveryLinks"
                    :key="link.name"
                    :tag="RouterLink"
                    size="large"
                    :to="{ name: link.name }">
                    <template #icon><ont-icon :name="link.icon" /></template>
                    {{ link.title }}
                </el-button>
            </div>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { RouterLink } from 'vue-router'
import { ElButton, ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import NavigationCard from './navigation-card.vue'
import type { WorkspaceApplication } from './application-navigation'
defineProps<{
    hasSearch?: boolean
    applications: WorkspaceApplication[]
    accountName: string
    recoveryLinks: { name: string; title: string; icon: string }[]
}>()
</script>
<style scoped>
.ont-home {
    max-width: 1100px;
    margin: 0 auto;
}
.ont-home-intro {
    padding: clamp(28px, 4vw, 54px) clamp(24px, 4vw, 48px);
    border-radius: 24px;
    margin-bottom: 36px;
    overflow-wrap: anywhere;
    position: relative;
    isolation: isolate;
}
.ont-home-intro::before {
    content: '';
    position: absolute;
    inset: 0;
    z-index: -1;
    border-radius: inherit;
    background: linear-gradient(
        95deg,
        var(--ont-shell-color),
        color-mix(in srgb, var(--ont-shell-color) 85%, transparent) 30%,
        transparent 75%
    );
}
h1 {
    font-size: clamp(28px, 3vw, 38px);
    font-weight: 650;
    margin: 0;
    letter-spacing: -0.03em;
}
h2 {
    font-size: var(--el-font-size-medium);
    font-weight: 500;
    color: var(--el-text-color-regular);
    margin: 12px 0 0;
}
.ont-section-heading {
    display: flex;
    align-items: baseline;
    gap: 12px;
    margin-bottom: 16px;
}
h3 {
    font-size: var(--el-font-size-large);
    font-weight: 600;
    margin: 0;
}
.ont-navigation-link h3 {
    font-size: var(--el-font-size-medium);
}
.ont-section-heading span {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
.ont-application-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
    gap: 18px;
}
.ont-home-tools {
    margin-top: 36px;
}
.ont-home-tools > div {
    display: flex;
    margin-top: 16px;
    gap: 12px;
    flex-wrap: wrap;
}
.ont-home-tools a {
    margin: 0;
    text-decoration: none;
}
.ont-home-tools .el-icon {
    font-size: 18px;
    color: var(--el-color-primary);
}
@media (max-width: 600px) {
    .ont-home-intro {
        border-radius: 16px;
        margin-bottom: 24px;
    }
    .ont-application-grid {
        gap: 12px;
    }
}
</style>
