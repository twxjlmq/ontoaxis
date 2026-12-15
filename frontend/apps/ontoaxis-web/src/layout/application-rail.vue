<template>
    <aside class="ont-application-rail">
        <router-link
            class="ont-brand-mark ont-app-mark"
            to="/"
            aria-label="OntoAxis 工作台">
            <ont-icon name="lucide:orbit" />
        </router-link>
        <nav
            aria-label="应用导航"
            class="ont-applications">
            <router-link
                to="/"
                class="ont-rail-link"
                aria-label="工作台"
                :class="{ 'is-selected': isHome }">
                <ont-icon name="lucide:house" />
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
                <ont-icon name="lucide:settings" />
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
    background: linear-gradient(
        var(--el-bg-color),
        var(--ont-shell-color) 34%,
        var(--el-bg-color)
    );
    border-right: 1px solid var(--el-border-color-lighter);
    color: var(--el-text-color-regular);
    display: flex;
    flex-direction: column;
    align-items: center;
    box-sizing: border-box;
    padding: 15px 0 20px;
    gap: 20px;
    overflow-y: auto;
}
.ont-brand-mark {
    font-size: 23px;
    flex: none;
}
.ont-applications,
.ont-rail-tools {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    width: 100%;
}
.ont-applications {
    flex: 1;
}
.ont-rail-link,
.ont-settings-rail {
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    width: 44px;
    min-height: 44px;
    gap: 4px;
    border-radius: 13px;
    color: inherit;
    font-size: 21px;
    text-decoration: none;
    transition:
        background-color 0.18s,
        color 0.18s;
}
.ont-settings-rail {
    padding: 6px 0;
}
.ont-settings-rail span {
    font-size: 11px;
}
.ont-rail-link:hover,
.ont-settings-rail:hover {
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.is-selected {
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-8);
}
.ont-application-rail a:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-rail-divider {
    width: 26px;
    border-top: 1px solid var(--el-border-color);
    margin: 4px 0;
}
.ont-rail-avatar {
    display: grid;
    place-items: center;
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
    width: 32px;
    height: 32px;
    border-radius: 50%;
    font-size: 14px;
    font-weight: 600;
}
@media (max-width: 600px) {
    .ont-application-rail {
        padding-top: 12px;
    }
    .ont-brand-mark {
        font-size: 20px;
    }
    .ont-rail-link,
    .ont-settings-rail {
        width: 38px;
        min-height: 38px;
    }
}
</style>
