<template>
    <el-dropdown
        ref="dropdown"
        trigger="click"
        placement="bottom-end"
        @command="handleCommand">
        <el-button
            text
            circle
            :aria-label="`切换外观主题，当前${currentOption.label}`"
            :title="`外观主题：${currentOption.label}`"
            aria-haspopup="menu"
            @keydown.esc.stop="dropdown?.handleClose()">
            <ont-icon
                :name="currentOption.icon"
                :size="18" />
        </el-button>
        <template #dropdown>
            <el-dropdown-menu>
                <el-dropdown-item
                    v-for="option in options"
                    :key="option.value"
                    :command="option.value"
                    :aria-current="
                        themePreference === option.value ? 'true' : undefined
                    ">
                    <span class="ont-theme-option">
                        <ont-icon :name="option.icon" />
                        <span>{{ option.label }}</span>
                        <span
                            class="ont-theme-check"
                            aria-hidden="true">
                            {{ themePreference === option.value ? '✓' : '' }}
                        </span>
                    </span>
                </el-dropdown-item>
            </el-dropdown-menu>
        </template>
    </el-dropdown>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import type { DropdownInstance } from 'element-plus'
import {
    ElButton,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
} from 'element-plus'
import OntIcon from '@ontoaxis/ui/icon'
import type { BasicColorSchema } from '@vueuse/core'
import { useThemePreference } from './use-theme-preference'

const themePreference = useThemePreference()
const dropdown = ref<DropdownInstance>()
const options: { value: BasicColorSchema; label: string; icon: string }[] = [
    { value: 'auto', label: '跟随系统', icon: 'Monitor' },
    { value: 'light', label: '浅色模式', icon: 'Sunny' },
    { value: 'dark', label: '深色模式', icon: 'Moon' },
]
const currentOption = computed(
    () =>
        options.find((option) => option.value === themePreference.value) ||
        options[0]
)

/** 下拉菜单仅接受声明过的主题，避免任意命令写入偏好。 */
function handleCommand(value: unknown): void {
    const option = options.find((option) => option.value === value)
    if (option) themePreference.value = option.value
}
</script>
<style scoped>
.ont-theme-option {
    display: flex;
    align-items: center;
    gap: 10px;
    min-height: 32px;
}
.ont-theme-check {
    width: 1em;
    margin-left: 12px;
    color: var(--el-color-primary);
}
</style>
