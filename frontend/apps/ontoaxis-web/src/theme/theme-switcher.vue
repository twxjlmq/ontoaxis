<template>
    <el-dropdown
        ref="dropdown"
        trigger="click"
        placement="bottom-end"
        @command="handleCommand">
        <button
            class="ont-theme-trigger"
            type="button"
            :aria-label="`切换外观主题，当前${currentOption.label}`"
            :title="`外观主题：${currentOption.label}`"
            aria-haspopup="menu"
            @keydown.esc.stop="dropdown?.handleClose()">
            <ont-icon :name="currentOption.icon" />
        </button>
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
import { ElDropdown, ElDropdownMenu, ElDropdownItem } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { themePreference, setThemePreference } from './theme'
import type { ThemePreference } from './theme'

const dropdown = ref<DropdownInstance>()
const options: { value: ThemePreference; label: string; icon: string }[] = [
    { value: 'system', label: '跟随系统', icon: 'Monitor' },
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
    if (option) setThemePreference(option.value)
}
</script>
<style scoped>
.ont-theme-trigger {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex: none;
    width: 32px;
    height: 32px;
    padding: 0;
    border: 0;
    border-radius: var(--el-border-radius-base);
    background: transparent;
    color: var(--el-text-color-regular);
    font-size: 18px;
    cursor: pointer;
}
.ont-theme-trigger:hover {
    color: var(--el-color-primary);
    background: var(--el-fill-color-light);
}
.ont-theme-trigger:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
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
