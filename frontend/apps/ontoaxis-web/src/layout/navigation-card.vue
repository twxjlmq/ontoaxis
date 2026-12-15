<template>
    <router-link
        class="ont-navigation-link"
        :to="to">
        <el-card
            class="ont-navigation-card"
            body-class="ont-navigation-content"
            shadow="hover">
            <ont-icon
                class="ont-navigation-icon"
                :data-icon="icon"
                :name="icon" />
            <div>
                <slot />
                <p v-if="description">{{ description }}</p>
            </div>
            <ont-icon
                class="ont-navigation-arrow"
                name="lucide:chevron-right" />
        </el-card>
    </router-link>
</template>
<script lang="ts" setup>
import type { RouteLocationRaw } from 'vue-router'
import { RouterLink } from 'vue-router'
import { ElCard } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'

defineProps<{
    to: RouteLocationRaw
    icon: string
    description?: string
}>()
</script>
<style scoped>
.ont-navigation-link {
    text-decoration: none;
    border-radius: 16px;
}
.ont-navigation-link:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-navigation-card {
    height: 100%;
    box-sizing: border-box;
}
.ont-navigation-card :deep(.ont-navigation-content) {
    display: flex;
    align-items: center;
    gap: 16px;
    box-sizing: border-box;
    height: 100%;
    overflow-wrap: anywhere;
}
.ont-navigation-icon {
    flex: none;
    padding: 11px;
    border-radius: 28%;
    font-size: 23px;
    color: var(--el-color-white);
    background: var(--ont-icon-blue);
}
.ont-navigation-icon[data-icon='Grid'],
.ont-navigation-icon[data-icon='lucide:panels-top-left'] {
    background: var(--ont-icon-violet);
}
.ont-navigation-icon[data-icon='Tools'],
.ont-navigation-icon[data-icon='lucide:mouse-pointer-click'] {
    background: var(--ont-icon-teal);
}
.ont-navigation-icon[data-icon='lucide:rotate-ccw'] {
    background: var(--ont-icon-orange);
}
p {
    margin: 5px 0 0;
    font-size: var(--el-font-size-small);
    color: var(--el-text-color-secondary);
    line-height: 1.6;
}
.ont-navigation-arrow {
    flex: none;
    margin-left: auto;
    color: var(--el-text-color-secondary);
}
</style>
