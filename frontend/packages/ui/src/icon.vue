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
import { getLucideIcon, loadLucideIcon } from './icons/lucide-catalog'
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
const lucideName = computed(() =>
    props.name.startsWith('lucide:') ? props.name.slice(7) : ''
)
watch(
    lucideName,
    (name) => {
        // 分块加载失败时保留菜单回退图标，不影响导航。
        if (name) void loadLucideIcon(name)?.catch(() => {})
    },
    { immediate: true }
)
const lucideIcon = computed(() => getLucideIcon(lucideName.value))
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
