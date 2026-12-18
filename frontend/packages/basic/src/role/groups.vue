<template>
    <el-collapse
        class="ont-dialog-section"
        @change="expand">
        <el-collapse-item
            name="groups"
            title="群组映射">
            <p class="ont-field-help">
                只授予群组的直属成员。子群组需单独绑定，成员关系以 Keycloak
                为准。
            </p>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
            <el-space
                v-if="expanded"
                wrap>
                <el-tree-select
                    :key="treeVersion"
                    v-model="groupId"
                    :props="treeProps"
                    node-key="id"
                    lazy
                    check-strictly
                    clearable
                    :load="loadDepartmentNodes"
                    :disabled="busy"
                    placeholder="选择直属群组"
                    aria-label="选择直属群组"
                    class="group-picker" />
                <el-button
                    type="primary"
                    :disabled="!groupId || busy || loading"
                    @click="save()">
                    <template #icon><ont-icon name="lucide:link" /></template>
                    绑定群组
                </el-button>
                <el-button
                    :loading="loading"
                    :disabled="busy"
                    @click="refresh">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    刷新群组
                </el-button>
            </el-space>
            <el-alert
                v-if="departmentError"
                :title="departmentError"
                type="warning"
                :closable="false" />
            <ont-data-table
                :data="groups"
                empty-text="尚未绑定群组">
                <group-column
                    label="群组路径"
                    prop="path"
                    min-width="180" />
                <ont-record-columns action="绑定" />
                <group-column
                    label="操作"
                    width="110">
                    <template #default="{ row }">
                        <el-button
                            link
                            type="danger"
                            :disabled="busy"
                            @click="pending = row">
                            <template #icon>
                                <ont-icon name="lucide:unlink" />
                            </template>
                            解绑
                        </el-button>
                    </template>
                </group-column>
            </ont-data-table>
        </el-collapse-item>
    </el-collapse>
    <ont-confirm-dialog
        v-if="pending"
        title="解除群组映射"
        :message="`解除“${pending.path}”的映射？仅通过该群组获得此角色的用户将失去对应权限。`"
        confirm-text="确认解绑"
        confirm-icon="lucide:unlink"
        @close="pending = null"
        @confirm="save(pending)" />
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCollapse,
    ElCollapseItem,
    ElSpace,
    ElTableColumn,
    ElTreeSelect,
    ElMessage,
} from 'element-plus'
import {
    OntDataTable,
    OntRecordColumns,
    OntIcon,
    OntConfirmDialog,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    type Role,
    type Group,
    bindGroup,
    unbindGroup,
    fetchGroups,
} from './api'
import { useDepartmentTree } from './use-department-tree'
const GroupColumn = ElTableColumn<Group>
const props = defineProps<{ role: Role }>()
const busy = defineModel<boolean>('busy', { required: true })
const emit = defineEmits<{ changed: [] }>()
const groups = ref<Group[]>([]),
    groupId = ref<string>(),
    pending = ref<Group | null>(null),
    error = ref(''),
    loading = ref(false),
    expanded = ref(false)
const {
    departmentError,
    treeVersion,
    treeProps,
    loadDepartmentNodes,
    retryDepartments,
} = useDepartmentTree('member')
function expand(names: unknown) {
    expanded.value = Array.isArray(names) && names.includes('groups')
    if (expanded.value) void refresh()
}
async function refresh() {
    if (loading.value) return
    loading.value = true
    groupId.value = undefined
    retryDepartments()
    error.value = ''
    try {
        groups.value = await fetchGroups(props.role.id)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function save(group?: Group | null) {
    if (busy.value || loading.value) return
    busy.value = true
    pending.value = null
    try {
        if (group) await unbindGroup(props.role.id, group.id)
        else if (groupId.value) await bindGroup(props.role.id, groupId.value)
        else return
        ElMessage.success(group ? '已解除群组映射' : '已绑定群组')
        await refresh()
        emit('changed')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
.group-picker {
    width: min(320px, 66vw);
}
</style>
