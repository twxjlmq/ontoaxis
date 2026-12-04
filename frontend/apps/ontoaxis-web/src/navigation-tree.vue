<template>
    <ul class="ont-navigation-tree">
        <li
            v-for="menu in children"
            :key="menu.id"
        >
            <template v-if="menu.kind === 'DIRECTORY'"
                ><span>{{ menu.name }}</span
                ><navigation-tree
                    :menus="menus"
                    :parent-id="menu.id"
                    :depth="depth + 1"
            /></template>
            <router-link
                v-else-if="menu.entryCode && paths[menu.entryCode]"
                :to="paths[menu.entryCode]"
                >{{ menu.name }}</router-link
            >
        </li>
    </ul>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import type { components } from '@ontoaxis/contract/management'
const props = withDefaults(
    defineProps<{
        menus: components['schemas']['Menu'][]
        parentId?: string | null
        depth?: number
    }>(),
    { parentId: null, depth: 0 }
)
const paths: Record<string, string> = {
    'access.roles': '/access/roles',
    'system.menus': '/system/menus',
}
const children = computed(() =>
    props.depth < 8
        ? props.menus.filter((menu) => menu.parentId === props.parentId)
        : []
)
</script>
<style scoped>
.ont-navigation-tree {
    padding-inline-start: 20px;
    list-style: none;
    margin: 8px 0;
}
li {
    margin-block: 10px;
}
a {
    color: var(--el-color-primary);
}
</style>
