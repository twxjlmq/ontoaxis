<template>
    <ont-list-page
        v-model="query"
        title="操作类型"
        description="维护菜单可配置的操作类型，编码用于识别实现的按钮。"
        search-label="搜索操作类型"
        search-placeholder="输入编码或名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @retry="load"
        @page-change="changePage">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                :disabled="loading"
                @click="openEditor(null)">
                新增操作类型
            </el-button>
        </template>
        <ont-data-table
            :data="items"
            empty-text="暂无操作类型">
            <el-table-column
                prop="code"
                label="编码"
                min-width="140" />
            <el-table-column
                prop="name"
                label="名称"
                min-width="140" />
            <el-table-column
                prop="description"
                label="说明"
                min-width="220"
                show-overflow-tooltip />
            <el-table-column
                label="来源"
                width="90">
                <template #default="scope">
                    <el-tag
                        v-if="operationType(scope.row).builtin"
                        type="info">
                        内置
                    </el-tag>
                    <span v-else>自定义</span>
                </template>
            </el-table-column>
            <el-table-column
                label="状态"
                width="100">
                <template #default="scope">
                    <ont-status-tag
                        :enabled="operationType(scope.row).enabled" />
                </template>
            </el-table-column>
            <el-table-column
                prop="sortOrder"
                label="排序"
                width="80" />
            <el-table-column
                label="操作"
                width="140">
                <template #default="scope">
                    <ont-row-actions>
                        <el-button
                            v-if="canOperate(path, 'update')"
                            link
                            type="primary"
                            @click="openEditor(operationType(scope.row))">
                            编辑
                        </el-button>
                        <el-button
                            v-if="canOperate(path, 'delete')"
                            link
                            type="danger"
                            :disabled="operationType(scope.row).builtin || busy"
                            @click="remove(operationType(scope.row))">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </el-table-column>
        </ont-data-table>
        <template #overlays>
            <operation-editor
                v-if="
                    showEditor &&
                    canOperate(path, editing ? 'update' : 'create')
                "
                :value="editing"
                @close="showEditor = false"
                @saved="saved" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, onMounted } from 'vue'
import { ElButton, ElTag, ElTableColumn, ElMessageBox } from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntStatusTag,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/platform'
import {
    fetchOperationTypes,
    deleteOperationType,
    operationType,
    type OperationType,
} from './api'
import OperationEditor from './edit.vue'
defineOptions({ name: 'OntOperationTypePage' })
const { canOperate } = usePermissions(),
    path = '/system/operation-types'
const items = ref<OperationType[]>([]),
    query = ref(''),
    page = ref(1),
    total = ref(0),
    loading = ref(false),
    busy = ref(false),
    error = ref(''),
    editing = ref<OperationType | null>(null),
    showEditor = ref(false)
function openEditor(value: OperationType | null) {
    editing.value = value
    showEditor.value = true
}
function saved() {
    showEditor.value = false
    void load()
}
let sequence = 0
async function load() {
    const ticket = ++sequence
    loading.value = true
    error.value = ''
    try {
        const data = await fetchOperationTypes(query.value, page.value)
        if (ticket === sequence) {
            items.value = data.items
            total.value = data.total
        }
    } catch (e) {
        if (ticket === sequence) error.value = failureMessage(e)
    } finally {
        if (ticket === sequence) loading.value = false
    }
}
function search() {
    page.value = 1
    void load()
}
function changePage(value: number) {
    page.value = value
    void load()
}
async function remove(value: OperationType) {
    if (busy.value || value.builtin || !canOperate(path, 'delete')) return
    try {
        await ElMessageBox.confirm(
            `确认删除操作类型“${value.name}”？`,
            '删除操作类型',
            {
                closeOnClickModal: false,
                confirmButtonText: '确定',
                cancelButtonText: '取消',
                type: 'warning',
            }
        )
    } catch {
        return
    }
    if (!canOperate(path, 'delete')) return
    busy.value = true
    try {
        await deleteOperationType(value.id)
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
