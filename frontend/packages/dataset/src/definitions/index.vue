<template>
    <dataset-preview
        v-if="view"
        :key="view"
        :id="view"
        @close="close"
        @pipeline="emit('pipeline', $event)"
        @object-type="(id, revision) => emit('objectType', id, revision)" />
    <ont-list-page
        v-else
        v-model="query"
        title="数据集"
        description="查看 Pipeline Builder 输出的数据集。"
        search-label="搜索数据集"
        search-placeholder="搜索数据集名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                :disabled="loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="can('pipeline:flow:read')"
                type="primary"
                @click="emit('pipeline')">
                <template #icon><ont-icon name="lucide:workflow" /></template>
                Pipeline Builder
            </el-button>
        </template>
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="applied ? '没有匹配的数据集' : '尚无数据集'">
            <column
                label="名称"
                min-width="198"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="view = row.id">
                        <template #icon>
                            <ont-icon name="lucide:table-2" />
                        </template>
                        {{ row.name }}
                    </el-button>
                </template>
            </column>
            <column
                label="描述"
                prop="description"
                min-width="179"
                show-overflow-tooltip />
            <column
                label="负责人"
                prop="owner"
                width="130"
                show-overflow-tooltip />
            <ont-record-columns />
            <column
                label="操作"
                width="90"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="view = row.id">
                        打开
                    </el-button>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
</template>
<script setup lang="ts">
import { ref, onBeforeUnmount, watch, onMounted } from 'vue'
import { ElButton, ElTableColumn } from 'element-plus'
import {
    OntRecordColumns,
    OntListPage,
    OntIcon,
    OntDataTable,
    usePermissions,
} from '@ontoaxis/ui'
import { findDatasets, errorMessage, type Summary } from './api'
import DatasetPreview from './dataset-preview.vue'
defineOptions({ name: 'DatasetsPage' })
const { datasetId } = defineProps<{ datasetId?: string }>()
const emit = defineEmits<{
    consumed: []
    objectType: [id: string, revision: number]
    pipeline: [flowId?: string]
}>()
const { can } = usePermissions()
const Column = ElTableColumn<Summary>
const rows = ref<Summary[]>([]),
    view = ref<string>(),
    page = ref(1),
    total = ref(0)
const query = ref(''),
    applied = ref(''),
    loading = ref(false),
    error = ref('')
let request: AbortController | undefined
async function load(target: number) {
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const result = await findDatasets(applied.value, target, current.signal)
        if (current.signal.aborted) return
        if (!result.items.length && target > 1) {
            void load(1)
            return
        }
        rows.value = result.items
        total.value = result.total
        page.value = target
    } catch (e) {
        if (!current.signal.aborted) {
            error.value = errorMessage(e)
            rows.value = []
            total.value = 0
        }
    } finally {
        if (request === current) loading.value = false
    }
}
function search() {
    applied.value = query.value.trim()
    void load(1)
}
function close() {
    view.value = undefined
    void load(page.value)
}
watch(
    () => datasetId,
    (id) => {
        if (id) {
            view.value = id
            emit('consumed')
        }
    },
    { immediate: true }
)
onMounted(() => {
    if (!view.value) void load(1)
})
onBeforeUnmount(() => request?.abort())
</script>
