<template>
    <section class="ont-home">
        <div class="ont-home-intro">
            <p class="ont-home-eyebrow">ONTOAXIS / WORKSPACE</p>
            <h1>工作空间</h1>
            <h2>你好，{{ accountName }}</h2>
            <p>连接数据、知识与行动。从一个应用开始。</p>
        </div>
        <div class="ont-section-heading">
            <h3>可用应用</h3>
            <span>{{ applications.length }} 个应用</span>
        </div>
        <div
            v-if="applications.length"
            class="ont-application-grid">
            <router-link
                v-for="application in applications"
                :key="application.menu.id"
                :to="application.target"
                class="ont-application-card">
                <span class="ont-application-icon">
                    <ont-icon :name="application.menu.icon" />
                </span>
                <div>
                    <h3>{{ application.menu.name }}</h3>
                    <p>{{ application.pages.length }} 个可访问页面</p>
                </div>
                <ont-icon
                    name="ArrowRight"
                    class="ont-card-arrow" />
            </router-link>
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
            <p>管理应用配置与访问权限。</p>
            <div>
                <router-link
                    v-for="link in recoveryLinks"
                    :key="link.name"
                    :to="{ name: link.name }">
                    <ont-icon :name="link.icon" />
                    {{ link.title }}
                </router-link>
            </div>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { RouterLink } from 'vue-router'
import { ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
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
    max-width: 1160px;
    margin: 0 auto;
    padding: 32px 12px;
}
.ont-home-intro {
    margin-bottom: 44px;
}
.ont-home-eyebrow {
    color: var(--el-color-primary);
    font-size: 11px;
    letter-spacing: 0.16em;
    font-weight: 600;
}
h1 {
    font-size: 32px;
    font-weight: 600;
    margin: 14px 0 20px;
    letter-spacing: -0.03em;
}
h2 {
    font-size: 16px;
    font-weight: 500;
    margin: 0 0 10px;
}
p {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.ont-section-heading {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 16px;
}
h3 {
    font-size: 14px;
    font-weight: 600;
    margin: 0;
}
.ont-section-heading span {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-application-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 270px), 1fr));
    gap: 18px;
}
.ont-application-card {
    border: 1px solid var(--el-border-color-lighter);
    background: var(--el-bg-color);
    border-radius: 6px;
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 24px;
    color: var(--el-text-color-primary);
    text-decoration: none;
    transition:
        border-color 0.15s,
        box-shadow 0.15s;
}
.ont-application-card:hover {
    border-color: var(--el-color-primary-light-5);
    box-shadow: var(--el-box-shadow-lighter);
}
.ont-application-card:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-application-icon {
    flex: none;
    font-size: 24px;
    color: var(--el-color-primary);
    padding: 10px;
    border-radius: 6px;
    background: var(--el-color-primary-light-9);
    display: flex;
}
.ont-application-card p {
    margin: 8px 0 0;
    font-size: 12px;
}
.ont-card-arrow {
    margin-left: auto;
    color: var(--el-text-color-placeholder);
}
.ont-home-tools {
    margin-top: 44px;
    padding-top: 24px;
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-home-tools > div {
    display: flex;
    gap: 24px;
    flex-wrap: wrap;
}
.ont-home-tools a {
    display: inline-flex;
    gap: 6px;
    align-items: center;
    color: var(--el-color-primary);
    font-size: 13px;
    text-decoration: none;
}
@media (max-width: 600px) {
    .ont-home {
        padding: 16px 0;
    }
    h1 {
        font-size: 27px;
    }
    .ont-application-card {
        padding: 20px 16px;
    }
}
</style>
