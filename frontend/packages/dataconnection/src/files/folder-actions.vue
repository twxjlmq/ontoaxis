<template>
    <div
        class="folder-actions"
        @click.stop>
        <el-dropdown
            ref="dropdown"
            trigger="click"
            :persistent="false"
            placement="bottom-end"
            :disabled="disabled"
            @command="command">
            <el-button
                text
                circle
                size="small"
                :disabled="disabled"
                :aria-label="folder.name + '的操作'"
                title="操作"
                aria-haspopup="menu"
                @keydown.esc.stop="dropdown?.handleClose()">
                <ont-icon
                    name="lucide:ellipsis"
                    :size="18" />
            </el-button>
            <template #dropdown>
                <el-dropdown-menu @keydown.esc.stop="dropdown?.handleClose()">
                    <el-dropdown-item
                        v-if="canUpdate"
                        command="renameFolder">
                        <span class="action">
                            <ont-icon name="lucide:folder-pen" />
                            重命名
                        </span>
                    </el-dropdown-item>
                    <el-dropdown-item
                        v-if="canUpdate"
                        command="moveFolder">
                        <span class="action">
                            <ont-icon name="lucide:folder-input" />
                            移动
                        </span>
                    </el-dropdown-item>
                    <el-dropdown-item
                        v-if="canDelete"
                        command="delete"
                        :divided="canUpdate">
                        <span class="action danger">
                            <ont-icon name="lucide:trash" />
                            删除
                        </span>
                    </el-dropdown-item>
                </el-dropdown-menu>
            </template>
        </el-dropdown>
    </div>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import {
    ElButton,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
    type DropdownInstance,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Folder } from './api'
import type { EditAction } from './folders'

const props = defineProps<{
    folder: Folder
    canUpdate: boolean
    canDelete: boolean
    disabled: boolean
}>()
const emit = defineEmits<{
    edit: [action: EditAction]
    delete: [folder: Folder]
}>()
const dropdown = ref<DropdownInstance>()
function command(type: string) {
    if (props.disabled) return
    const folder = props.folder
    if (type === 'delete') emit('delete', folder)
    else if (type === 'renameFolder' || type === 'moveFolder')
        emit('edit', { type, folder })
}
</script>
<style scoped>
.folder-actions,
.action {
    display: flex;
    align-items: center;
    gap: 8px;
}
.danger {
    color: var(--el-color-danger);
}
</style>
