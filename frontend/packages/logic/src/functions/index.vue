<template>
    <ont-list-page
        v-model="keyword"
        title="函数"
        description="使用 Logic 组合计算步骤、测试结果并发布可重复执行的函数。"
        search-label="搜索函数"
        search-placeholder="搜索函数名称或 API 名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="emit('design')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建函数
            </el-button>
        </template>
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="loading ? '正在加载…' : '暂无匹配的函数'">
            <column
                label="函数"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('design', row.id)">
                        {{ row.name }}
                    </el-button>
                    <small>{{ row.code }}</small>
                </template>
            </column>
            <column
                label="说明"
                prop="description"
                min-width="190"
                show-overflow-tooltip />
            <column
                label="发布版本"
                width="182">
                <template #default="{ row }">
                    <el-tag :type="row.release ? 'success' : 'info'">
                        {{ row.release ? 'V' + row.release : '草稿' }}
                    </el-tag>
                    <span v-if="row.release && row.changed">有未发布更改</span>
                </template>
            </column>
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                :width="can('wiki:article:read') ? 207 : 122">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="emit('design', row.id)">
                            打开
                        </el-button>
                        <el-button
                            v-if="can('wiki:article:read')"
                            link
                            type="primary"
                            @click="emit('knowledge', row.id)">
                            相关知识
                        </el-button>
                        <el-button
                            link
                            type="danger"
                            v-if="!row.release && canOperate(path, 'delete')"
                            @click="removing = row">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
    <ont-management-dialog
        v-if="removing"
        title="删除草稿"
        :busy="busy"
        @close="cancel">
        <p>确定删除“{{ removing.name }}”的草稿吗？此操作无法撤销。</p>
        <el-alert
            v-if="removeError"
            :title="removeError"
            type="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="cancel">
                取消
            </el-button>
            <el-button
                type="danger"
                :loading="busy"
                @click="remove">
                确认删除
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton, ElAlert, ElTableColumn, ElTag } from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntManagementDialog,
    OntRowActions,
    OntRecordColumns,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchFunctions, deleteFunction, path, type Summary } from './api'
import { useLogicPage } from './use-logic-page'
defineOptions({ name: 'LogicFunctionsPage', inheritAttrs: false })
const Column = ElTableColumn<Summary>
const emit = defineEmits<{ design: [id?: string]; knowledge: [id: string] }>()
const { canOperate, can } = usePermissions()
const keyword = ref(''),
    removing = ref<Summary>()
const busy = ref(false),
    removeError = ref('')
let applied = ''
const { page, load, rows, loading, error, total } = useLogicPage((p, s) =>
    fetchFunctions(applied, p, s)
)
useListRefresh(path, () => load(page.value))
function search() {
    applied = keyword.value.trim()
    void load()
}
function cancel() {
    removing.value = undefined
    removeError.value = ''
}
async function remove() {
    if (!removing.value || busy.value) return
    busy.value = true
    try {
        await deleteFunction(removing.value)
        cancel()
        await load(page.value)
    } catch (e) {
        removeError.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
small {
    display: block;
    color: var(--el-text-color-secondary);
}
</style>
