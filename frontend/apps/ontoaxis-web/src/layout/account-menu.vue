<template>
    <el-dropdown
        ref="dropdown"
        trigger="click"
        placement="bottom-end"
        @command="handleCommand">
        <button
            class="ont-account-trigger"
            type="button"
            :aria-label="`用户菜单：${accountName}`"
            aria-haspopup="menu"
            :aria-busy="loading"
            :disabled="loading"
            @keydown.esc.stop="dropdown?.handleClose()">
            <el-avatar
                class="ont-account-avatar"
                :size="40"
                aria-hidden="true">
                {{ avatarText }}
            </el-avatar>
        </button>
        <template #dropdown>
            <section
                class="ont-account-panel"
                aria-label="当前用户信息">
                <el-card
                    class="ont-account-summary"
                    body-class="ont-account-details">
                    <el-avatar
                        class="ont-profile-avatar"
                        :size="56"
                        aria-hidden="true">
                        {{ avatarText }}
                    </el-avatar>
                    <strong
                        class="ont-account-name"
                        :title="accountName">
                        {{ accountName }}
                    </strong>
                    <span class="ont-account-username">
                        用户名：{{ username || '未提供' }}
                    </span>
                    <el-tag
                        v-if="administrator"
                        type="info"
                        effect="plain">
                        系统管理员
                    </el-tag>
                </el-card>
                <el-dropdown-menu>
                    <el-dropdown-item
                        class="ont-account-action"
                        command="profile">
                        <ont-icon name="lucide:user-round" />
                        个人中心
                    </el-dropdown-item>
                    <el-dropdown-item
                        class="ont-account-action"
                        command="logout"
                        :disabled="loading">
                        <ont-icon name="SwitchButton" />
                        <span>安全退出</span>
                    </el-dropdown-item>
                </el-dropdown-menu>
            </section>
        </template>
    </el-dropdown>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import type { DropdownInstance } from 'element-plus'
import {
    ElAvatar,
    ElCard,
    ElTag,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'

import { useRouter } from 'vue-router'
const router = useRouter()
const dropdown = ref<DropdownInstance>()
const props = defineProps<{
    accountName: string
    username?: string
    administrator: boolean
    loading: boolean
}>()
const emit = defineEmits<{ logout: [] }>()
const avatarText = computed(
    () => Array.from(props.accountName)[0]?.toLocaleUpperCase() || '?'
)

/** 仅确认的退出命令可触发提交；等待期间阻止重复操作。 */
function handleCommand(command: unknown) {
    if (command === 'profile' && !props.loading)
        void router.push({ name: 'profile' })
    if (command === 'logout' && !props.loading) emit('logout')
}
</script>
<style scoped>
.ont-account-trigger {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 44px;
    height: 44px;
    padding: 2px;
    border: 0;
    border-radius: 50%;
    background: transparent;
    color: var(--el-text-color-regular);
    font: inherit;
    cursor: pointer;
}
.ont-account-trigger:hover {
    background: var(--el-color-primary-light-8);
}
.ont-account-trigger:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-account-trigger:disabled {
    cursor: wait;
    opacity: 0.6;
}
.ont-account-avatar,
.ont-profile-avatar {
    flex: none;
    background: linear-gradient(145deg, #277bf1, #5440c9);
    color: var(--el-color-white);
    font-weight: 600;
}
.ont-account-avatar {
    font-size: 18px;
}
.ont-account-panel {
    width: min(280px, calc(100vw - 40px));
    padding: 8px;
    box-sizing: border-box;
    color: var(--el-text-color-primary);
}
.ont-account-summary :deep(.ont-account-details) {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    text-align: center;
}
.ont-profile-avatar {
    font-size: 24px;
}
.ont-account-name {
    max-width: 100%;
    overflow-wrap: anywhere;
    font-size: var(--el-font-size-base);
    line-height: 1.5;
    font-weight: 500;
}
.ont-account-username {
    max-width: 100%;
    overflow-wrap: anywhere;
    font-size: var(--el-font-size-base);
    line-height: 1.5;
    color: var(--el-text-color-secondary);
}
.ont-account-action {
    display: flex;
    align-items: center;
    gap: 10px;
    min-height: 40px;
    font-family: inherit;
    font-size: var(--el-font-size-base);
    font-weight: 400;
}
</style>
