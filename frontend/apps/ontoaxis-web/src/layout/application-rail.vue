<template>
    <aside class="ont-application-rail">
        <router-link
            class="ont-brand-mark"
            to="/"
            aria-label="OntoAxis 工作台">
            <ont-icon name="Grid" />
        </router-link>
        <nav
            aria-label="应用导航"
            class="ont-applications">
            <router-link
                to="/"
                class="ont-rail-link"
                aria-label="工作台"
                :class="{ 'is-selected': isHome }">
                <ont-icon name="HomeFilled" />
            </router-link>
            <span class="ont-rail-divider" />
            <el-tooltip
                v-for="application in applications"
                :key="application.menu.id"
                :content="application.menu.name"
                placement="right">
                <router-link
                    v-slot="{ href, navigate }"
                    :to="application.target"
                    custom>
                    <a
                        :href="href"
                        class="ont-rail-link"
                        :class="{
                            'is-selected': activeId === application.menu.id,
                        }"
                        :aria-label="application.menu.name"
                        :aria-current="
                            activeId === application.menu.id
                                ? 'true'
                                : undefined
                        "
                        @click="navigate">
                        <ont-icon :name="application.menu.icon" />
                    </a>
                </router-link>
            </el-tooltip>
        </nav>
        <nav
            aria-label="管理工具"
            class="ont-rail-tools">
            <router-link
                class="ont-settings-rail"
                :to="{ name: 'system.settings' }"
                aria-label="系统设置"
                :class="{ 'is-selected': isSettings }">
                <ont-icon name="Setting" />
                <span>设置</span>
            </router-link>
        </nav>
        <span
            class="ont-rail-avatar"
            :title="accountName">
            {{ accountName.slice(0, 1).toUpperCase() }}
        </span>
    </aside>
</template>
<script lang="ts" setup>
import { RouterLink } from 'vue-router'
import { ElTooltip } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { WorkspaceApplication } from './application-navigation'
defineProps<{
    applications: WorkspaceApplication[]
    activeId?: string
    isHome: boolean
    isSettings: boolean
    accountName: string
}>()
</script>
<style scoped>
.ont-application-rail {
    width: var(--ont-rail-width);
    flex: none;
    background: var(--ont-rail-bg);
    color: var(--ont-rail-text);
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 16px 0;
    gap: 20px;
    overflow-y: auto;
}
.ont-brand-mark {
    color: var(--el-color-primary-light-3);
    font-size: 27px;
    display: grid;
    place-items: center;
    height: 36px;
}
.ont-applications,
.ont-rail-tools {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    width: 100%;
}
.ont-applications {
    flex: 1;
}
.ont-rail-link {
    display: grid;
    place-items: center;
    width: 42px;
    height: 42px;
    border-radius: 6px;
    color: inherit;
    font-size: 21px;
    text-decoration: none;
    border: 1px solid transparent;
    box-sizing: border-box;
}
.ont-rail-link:hover,
.ont-rail-link.is-selected {
    color: var(--el-color-white);
    background: var(--ont-rail-active);
}
.ont-rail-link.is-selected {
    box-shadow: inset 3px 0 var(--el-color-primary-light-3);
}
.ont-rail-link:focus-visible {
    outline: 2px solid var(--el-color-primary-light-3);
    outline-offset: 2px;
}
.ont-rail-divider {
    width: 24px;
    border-top: 1px solid var(--ont-rail-active);
    margin: 4px 0;
}
.ont-rail-avatar {
    display: grid;
    place-items: center;
    background: var(--ont-rail-active);
    color: var(--el-color-white);
    width: 30px;
    height: 30px;
    border-radius: 50%;
    font-size: 13px;
}
.ont-settings-rail {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    padding: 10px 8px;
    color: inherit;
    text-decoration: none;
    border-radius: 6px;
    font-size: 20px;
}
.ont-settings-rail span {
    font-size: 10px;
}
.ont-settings-rail:hover,
.ont-settings-rail.is-selected {
    background: var(--ont-rail-active);
    color: var(--el-color-white);
}
.ont-settings-rail:focus-visible {
    outline: 2px solid var(--el-color-primary-light-3);
    outline-offset: 2px;
}
</style>
