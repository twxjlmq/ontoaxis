<template>
    <link-workspace
        v-if="editing"
        :id="editing.id"
        @close="close" />
    <ont-list-page
        v-else
        v-model="keyword"
        title="关联类型"
        description="定义对象之间的关联，管理双向名称、基数和数据来源。"
        search-label="搜索关联类型"
        search-placeholder="搜索关联名称或 API 名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'read')"
                @click="showProjection = true">
                <template #icon><ont-icon name="lucide:network" /></template>
                图投影
            </el-button>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="editing = { id: '' }">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建关联类型
            </el-button>
        </template>
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="loading ? '正在加载…' : '暂无匹配的关联类型'">
            <column
                label="关联类型"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="editing = { id: row.id }">
                        {{ row.definition.forwardName }} /
                        {{ row.definition.reverseName }}
                    </el-button>
                    <small>{{ row.definition.code }}</small>
                </template>
            </column>
            <column
                label="对象类型"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ row.sourceTypeName }} → {{ row.targetTypeName }}
                </template>
            </column>
            <column
                label="基数"
                width="104">
                <template #default="{ row }">
                    <el-tag>
                        {{ cardinalities[row.definition.cardinality] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="数据来源"
                width="110">
                <template #default="{ row }">
                    {{
                        row.definition.mode === 'DATASET'
                            ? '关系数据集'
                            : '外键'
                    }}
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
                :width="can('wiki:article:read') ? 161 : 76"
                fixed="right">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            type="primary"
                            link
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
        <template #overlays>
            <graph-projection
                v-if="showProjection"
                @close="showProjection = false" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { ElButton, ElTableColumn, ElTag } from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntRecordColumns,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { cardinalities, fetchLinks, path, type LinkType } from './api'
import { useObjectPage } from '../use-object-page'
import LinkWorkspace from './link-workspace.vue'
import GraphProjection from './graph-projection.vue'
defineOptions({ name: 'LinkTypesPage' })
const Column = ElTableColumn<LinkType>
const emit = defineEmits<{ knowledge: [id: string] }>()
const { canOperate, can } = usePermissions()
const keyword = ref(''),
    editing = ref<{ id: string }>(),
    showProjection = ref(false)
let applied = ''
const { page, total, rows, loading, error, load } = useObjectPage(
    (target, signal) => fetchLinks(applied, target, signal)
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
