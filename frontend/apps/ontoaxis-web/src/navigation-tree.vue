<template>
    <ul class="ont-navigation-tree">
        <li
            v-for="menu in children"
            :key="menu.id">
            <template v-if="menu.menuType === 'DIRECTORY'">
                <div class="ont-navigation-group">
                    <ont-icon :name="menu.icon" />
                    <span>{{ menu.name }}</span>
                </div>
                <navigation-tree
                    :menus="menus"
                    :parent-id="menu.id"
                    :application-id="applicationId"
                    :depth="depth + 1" />
            </template>
            <router-link
                v-else-if="
                    menu.routePath &&
                    router.resolve(menu.routePath).name !== 'not-found'
                "
                :to="pageTarget(menu, applicationId)"
                class="ont-navigation-link"
                :class="{ 'is-selected': route.path === menu.routePath }">
                <ont-icon :name="menu.icon" />
                <span>{{ menu.name }}</span>
            </router-link>
        </li>
    </ul>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { OntIcon } from '@ontoaxis/ui'
import {
    pageTarget,
    type NavigationMenu,
} from './layout/application-navigation'
const router = useRouter(),
    route = useRoute()
const props = withDefaults(
    defineProps<{
        menus: NavigationMenu[]
        parentId: string | null
        applicationId: string
        depth?: number
    }>(),
    { depth: 0 }
)
const children = computed(() =>
    props.depth < 8
        ? props.menus
              .filter((menu) => menu.parentId === props.parentId)
              .sort(
                  (a, b) =>
                      a.sortOrder - b.sortOrder || a.id.localeCompare(b.id)
              )
        : []
)
</script>
<style scoped>
.ont-navigation-tree {
    list-style: none;
    margin: 0;
    padding: 0;
}
.ont-navigation-tree .ont-navigation-tree {
    padding-inline-start: 12px;
}
.ont-navigation-group {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 16px 12px 6px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
    font-weight: 600;
}
.ont-navigation-link {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 10px 12px;
    border-radius: var(--el-border-radius-base);
    color: var(--el-text-color-regular);
    font-size: var(--el-font-size-base);
    text-decoration: none;
    margin: 4px 0;
    min-width: 0;
}
.ont-navigation-link span {
    overflow-wrap: anywhere;
}
.ont-navigation-link:hover {
    background: var(--el-color-primary-light-9);
}
.ont-navigation-link.is-selected {
    color: var(--el-color-white);
    background: var(--ont-action-blue);
    font-weight: 600;
}
.ont-navigation-link .el-icon {
    font-size: 18px;
    flex: none;
}
.ont-navigation-link:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
</style>
