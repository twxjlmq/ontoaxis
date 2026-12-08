<template>
    <el-icon aria-hidden="true">
        <iconify-icon
            v-if="lucideIcon"
            :icon="lucideIcon" />
        <component
            v-else
            :is="Object.hasOwn(icons, name) ? icons[name] : Menu" />
    </el-icon>
</template>
<script lang="ts" setup>
import type { Component } from 'vue'
import { computed, watch } from 'vue'
import { Icon as IconifyIcon } from '@iconify/vue/offline'
import { lucideCatalog, loadLucideCatalog } from './icons/lucide-catalog'
import { ElIcon } from 'element-plus'
import {
    Setting,
    User,
    Menu,
    Folder,
    Document,
    HomeFilled,
    Grid,
    Tools,
    DataAnalysis,
    Refresh,
    Search,
    ArrowRight,
    ArrowDown,
    Expand,
    SwitchButton,
    Monitor,
    Sunny,
    Moon,
    QuestionFilled,
} from '@element-plus/icons-vue'
defineOptions({ name: 'OntIcon' })
const props = defineProps<{ name: string }>()
watch(
    () => props.name,
    (name) => {
        if (name.startsWith('lucide:')) void loadLucideCatalog().catch(() => {})
    },
    { immediate: true }
)
const lucideIcon = computed(() => {
    if (!props.name.startsWith('lucide:')) return undefined
    const data = lucideCatalog.value
    const key = props.name.slice(7)
    const icon =
        data && Object.hasOwn(data.icons, key) ? data.icons[key] : undefined
    return icon
        ? { width: data?.width || 24, height: data?.height || 24, ...icon }
        : undefined
})
const icons: Record<string, Component> = {
    Setting,
    User,
    Menu,
    Folder,
    Document,
    HomeFilled,
    Grid,
    Tools,
    DataAnalysis,
    Refresh,
    Search,
    ArrowRight,
    ArrowDown,
    Expand,
    SwitchButton,
    Monitor,
    Sunny,
    Moon,
    QuestionFilled,
}
</script>
