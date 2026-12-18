<template>
    <el-card
        class="folder-panel"
        role="region"
        aria-label="文件目录"
        body-class="ont-card-table">
        <template #header>
            <div class="folder-heading">
                <h3>文件目录</h3>
                <el-button
                    v-if="canCreate"
                    :disabled="disabled"
                    type="primary"
                    link
                    @click="emit('create')">
                    <template #icon>
                        <ont-icon name="lucide:folder-plus" />
                    </template>
                    新建
                </el-button>
            </div>
        </template>
        <el-tree
            class="folder-tree"
            :data="nodes"
            :props="{ label: 'name' }"
            node-key="id"
            :current-node-key="current"
            :default-expanded-keys="expanded"
            :expand-on-click-node="false"
            highlight-current
            :indent="12"
            @node-click="open">
            <template #default="{ data }">
                <div
                    class="folder-row"
                    :class="{ active: data.id === current }">
                    <ont-icon
                        :name="
                            data.id === current
                                ? 'lucide:folder-open'
                                : 'lucide:folder'
                        " />
                    <span
                        class="folder-name"
                        :title="data.name">
                        {{ data.name }}
                    </span>
                    <folder-actions
                        v-if="data.folder && (canUpdate || canDelete)"
                        :folder="data.folder"
                        :can-update="canUpdate"
                        :can-delete="canDelete"
                        :disabled="disabled"
                        @edit="emit('edit', $event)"
                        @delete="emit('delete', $event)" />
                </div>
            </template>
        </el-tree>
    </el-card>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElCard, ElTree } from 'element-plus'
import FolderActions from './folder-actions.vue'
import { OntIcon } from '@ontoaxis/ui'
import type { Folder } from './api'
import type { FolderNode, EditAction } from './folders'

const props = defineProps<{
    root: FolderNode
    current: string
    expanded: string[]
    disabled: boolean
    canCreate: boolean
    canUpdate: boolean
    canDelete: boolean
}>()
const nodes = computed(() => [props.root])
const emit = defineEmits<{
    open: [node: FolderNode]
    create: []
    edit: [action: EditAction]
    delete: [folder: Folder]
}>()
function open(node: FolderNode) {
    if (!props.disabled) emit('open', node)
}
</script>
<style scoped>
.folder-panel {
    min-width: 0;
}
.folder-heading,
.folder-row {
    display: flex;
    align-items: center;
    gap: 8px;
}
.folder-heading {
    min-height: var(--el-component-size);
    justify-content: space-between;
}
.folder-heading h3 {
    margin: 0;
    font-size: var(--el-font-size-base);
    font-weight: 600;
}
.folder-tree {
    --el-tree-node-content-height: 38px;
    padding: 10px 8px;
    max-height: 68vh;
    overflow: auto;
}
.folder-row {
    flex: 1;
    min-width: 0;
    padding-right: 6px;
}
.folder-row.active {
    color: var(--el-color-primary);
    font-weight: 600;
}
.folder-name {
    flex: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
@media (max-width: 960px) {
    .folder-tree {
        max-height: 180px;
    }
    .folder-heading {
        min-height: 24px;
    }
}
</style>
