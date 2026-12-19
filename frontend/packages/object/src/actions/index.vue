<template>
    <action-workspace
        v-if="editing"
        :id="editing.id"
        @close="close" />
    <ont-list-page
        v-else
        v-model="keyword"
        title="动作类型"
        description="定义用户可以对对象和关联执行的操作、表单参数及提交条件。"
        search-label="搜索动作类型"
        search-placeholder="搜索动作名称或 API 名称"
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
                @click="editing = { id: '' }">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建动作类型
            </el-button>
        </template>
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="loading ? '正在加载…' : '暂无匹配的动作类型'">
            <column
                label="动作类型"
                min-width="220"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="editing = { id: row.id }">
                        {{ row.definition.name }}
                    </el-button>
                    <small>{{ row.definition.code }}</small>
                </template>
            </column>
            <column
                label="对象类型"
                prop="typeName"
                min-width="148"
                show-overflow-tooltip />
            <column
                label="规则"
                min-width="110">
                <template #default="{ row }">
                    {{ effects[row.definition.effect] }}
                </template>
            </column>
            <column
                label="状态"
                width="105">
                <template #default="{ row }">
                    <el-tag
                        :type="
                            row.definition.status === 'ACTIVE'
                                ? 'success'
                                : 'info'
                        ">
                        {{ statuses[row.definition.status] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="版本"
                width="80">
                <template #default="{ row }">V{{ row.version }}</template>
            </column>
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                :width="can('wiki:article:read') ? 161 : 76">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="editing = { id: row.id }">
                            详情
                        </el-button>
                        <el-button
                            v-if="can('wiki:article:read')"
                            link
                            type="primary"
                            @click="emit('knowledge', row.id)">
                            相关知识
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton, ElTableColumn, ElTag } from 'element-plus'
import {
    OntListPage,
    OntRowActions,
    OntIcon,
    OntRecordColumns,
    OntDataTable,
    usePermissions,
} from '@ontoaxis/ui'
import { effects, path, fetchActions, type Action } from './api'
import { statuses } from '../types/rules'
import { useObjectPage } from '../use-object-page'
import ActionWorkspace from './action-workspace.vue'
defineOptions({ name: 'ActionTypesPage' })
const Column = ElTableColumn<Action>
const emit = defineEmits<{ knowledge: [id: string] }>()
const { canOperate, can } = usePermissions()
const editing = ref<{ id: string }>(),
    keyword = ref('')
let applied = ''
const { load, rows, total, loading, page, error } = useObjectPage((p, s) =>
    fetchActions(applied, p, s)
)
function search() {
    applied = keyword.value.trim()
    void load()
}
function close() {
    editing.value = undefined
    void load(page.value)
}
</script>
<style scoped>
small {
    display: block;
    color: var(--el-text-color-secondary);
}
</style>
