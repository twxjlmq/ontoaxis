<template>
    <logic-editor
        v-if="selected"
        :id="selected.id"
        :version="selected.version"
        :register-leave-guard="registerLeaveGuard"
        @close="close" />
    <ont-list-page
        v-else
        v-model="query"
        title="AIP Logic"
        description="组合模型、知识与函数，逐步调试并发布可调用的版本。"
        search-label="搜索函数"
        search-placeholder="输入函数名称"
        :loading="loading"
        :page="page"
        :total="total"
        :error="error"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="start">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建 AI 函数
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            row-key="id"
            empty-text="没有找到 AI 函数">
            <column
                label="函数"
                min-width="185"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="open(row.id)">
                        {{ row.name }}
                    </el-button>
                </template>
            </column>
            <column
                label="说明"
                prop="description"
                min-width="160"
                show-overflow-tooltip />
            <column
                label="发布版本"
                width="160">
                <template #default="{ row }">
                    <el-tag :type="row.release ? 'success' : 'info'">
                        {{ row.release ? 'V' + row.release : '草稿' }}
                    </el-tag>
                    {{ row.release && !row.published ? '有新修订' : '' }}
                </template>
            </column>
            <ont-record-columns />
            <column
                fixed="right"
                label="操作"
                width="190">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="open(row.id)">
                            打开
                        </el-button>
                        <el-button
                            v-if="row.release && canOperate(path, 'execute')"
                            link
                            type="primary"
                            @click="open(row.id, row.release)">
                            运行发布版
                        </el-button>
                        <el-button
                            v-if="canOperate(path, 'delete')"
                            link
                            type="danger"
                            @click="remove = row">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="creating"
                title="新建 AI 函数"
                :busy="busy"
                save-text="创建"
                :save-disabled="!name.trim()"
                @close="creating = false"
                @save="create">
                <el-form
                    label-position="top"
                    @submit.prevent="create">
                    <el-form-item
                        required
                        label="函数名称">
                        <el-input
                            v-model="name"
                            maxlength="100"
                            placeholder="例如，分析客户反馈" />
                    </el-form-item>
                    <el-form-item label="说明">
                        <el-input
                            v-model="description"
                            type="textarea"
                            maxlength="1000"
                            placeholder="描述函数的用途" />
                    </el-form-item>
                </el-form>
                <el-alert
                    v-if="issue"
                    :title="issue"
                    type="error"
                    :closable="false" />
            </ont-management-dialog>
            <ont-confirm-dialog
                v-if="remove"
                title="删除 AI 函数"
                :message="
                    '确认删除“' +
                    remove.name +
                    '”及其所有版本吗？删除后无法继续调用。'
                "
                confirm-text="确认删除"
                confirm-icon="lucide:trash-2"
                :busy="busy"
                @close="remove = undefined"
                @confirm="erase" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    OntRowActions,
    OntManagementDialog,
    OntConfirmDialog,
    OntIcon,
    usePermissions,
    useListRefresh,
    notifyListChange,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    path,
    listFunctions,
    createFunction,
    deleteFunction,
    type Summary,
} from './api'
import LogicEditor from './logic-editor.vue'
defineOptions({ name: 'AipLogic', inheritAttrs: false })
defineProps<{ registerLeaveGuard: (guard: () => Promise<boolean>) => void }>()
const Column = ElTableColumn<Summary>
const { canOperate } = usePermissions()
const selected = ref<{ id: string; version: number }>(),
    remove = ref<Summary>(),
    rows = shallowRef<Summary[]>([])
const query = ref(''),
    name = ref(''),
    description = ref(''),
    issue = ref(''),
    error = ref('')
const loading = ref(false),
    busy = ref(false),
    creating = ref(false),
    total = ref(0),
    page = ref(1)
let applied = '',
    controller: AbortController | undefined
function start() {
    name.value = description.value = issue.value = ''
    creating.value = true
}
function search() {
    applied = query.value.trim()
    void load()
}
async function load(next = 1) {
    if (selected.value) return
    controller?.abort()
    const active = (controller = new AbortController())
    error.value = ''
    loading.value = true
    rows.value = []
    try {
        const data = await listFunctions(applied, next, active.signal)
        if (active.signal.aborted) return
        if (!data.items.length && next > 1) {
            void load(next - 1)
            return
        }
        rows.value = data.items
        page.value = next
        total.value = data.total
    } catch (e) {
        if (!active.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!active.signal.aborted) loading.value = false
    }
}
function open(id: string, version = 0) {
    controller?.abort()
    selected.value = { id, version }
}
function close() {
    selected.value = undefined
    void load(page.value)
}
async function create() {
    if (busy.value || !name.value.trim() || !canOperate(path, 'create')) return
    busy.value = true
    issue.value = ''
    try {
        const result = await createFunction(
            name.value.trim(),
            description.value
        )
        creating.value = false
        notifyListChange(path)
        open(result.summary.id)
    } catch (e) {
        issue.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function erase() {
    if (busy.value || !remove.value || !canOperate(path, 'delete')) return
    busy.value = true
    try {
        await deleteFunction(remove.value)
        notifyListChange(path)
        await load(page.value)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
        remove.value = undefined
    }
}
onScopeDispose(() => controller?.abort())
useListRefresh(path, () => load(page.value))
void load()
</script>
