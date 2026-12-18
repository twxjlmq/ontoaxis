<template>
    <ont-management-dialog
        :title="reference ? '选择引用类型' : '选择数据集'"
        width="min(94vw,740px)"
        :busy="fetching"
        @close="emit('close')">
        <form
            class="ont-picker-search"
            @submit.prevent="search">
            <el-input
                v-model="query"
                clearable
                aria-label="搜索名称"
                placeholder="输入名称搜索" />
            <el-button
                native-type="submit"
                :loading="loading">
                搜索
            </el-button>
        </form>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="load(page)">
                重新加载
            </el-button>
        </el-alert>
        <ont-data-table
            :data="rows"
            row-key="id"
            :empty-text="loading ? '加载中…' : '未找到结果'"
            max-height="360">
            <column
                label="名称"
                min-width="150"
                prop="name"
                show-overflow-tooltip />
            <column
                :label="reference ? 'API 名称' : '说明'"
                min-width="124"
                prop="description"
                show-overflow-tooltip />
            <column
                label="当前版本"
                width="104">
                <template #default="{ row }">
                    {{ row.revision ? 'V' + row.revision : '—' }}
                </template>
            </column>
            <column
                width="88"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        :disabled="
                            !row.revision ||
                            row.id === exclude ||
                            fetching ||
                            loading
                        "
                        @click="choose(row)">
                        选择
                    </el-button>
                </template>
            </column>
        </ont-data-table>
        <template #footer>
            <el-pagination
                layout="total, prev, next"
                :page-size="20"
                :total="total"
                :current-page="page"
                :disabled="loading || fetching"
                @current-change="load" />
            <el-button
                :disabled="fetching"
                @click="emit('close')">
                取消
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import {
    ElInput,
    ElButton,
    ElTableColumn,
    ElPagination,
    ElAlert,
} from 'element-plus'
import { OntDataTable, OntManagementDialog } from '@ontoaxis/ui'
import {
    findTypes,
    findDatasets,
    fetchDataset,
    message,
    type Dataset,
} from './api'
const { reference, exclude } = defineProps<{
    reference?: boolean
    exclude?: string
}>()
const emit = defineEmits<{
    close: []
    dataset: [value: Dataset]
    type: [id: string, name: string]
}>()
type Choice = {
    id: string
    name: string
    description: string
    revision: number
}
const Column = ElTableColumn<Choice>
const page = ref(1),
    total = ref(0),
    loading = ref(false),
    fetching = ref(false),
    error = ref(''),
    query = ref('')
const rows = ref<Choice[]>([])
let controller: AbortController | undefined,
    applied = ''
function search() {
    applied = query.value.trim()
    void load(1)
}
async function load(target: number) {
    if (fetching.value) return
    controller?.abort()
    const current = (controller = new AbortController())
    loading.value = true
    error.value = ''
    rows.value = []
    try {
        const result = reference
            ? await findTypes(applied, target, current.signal)
            : await findDatasets(applied, target, current.signal)
        if (current.signal.aborted) return
        rows.value = result.items.map((row) => ({
            id: row.id,
            name: row.name,
            ...('revision' in row
                ? {
                      description: row.description || '—',
                      revision: row.revision,
                  }
                : { description: row.code, revision: row.publishedVersion }),
        }))
        page.value = target
        total.value = result.total
    } catch (e) {
        if (!current.signal.aborted) error.value = message(e)
    } finally {
        if (controller === current) loading.value = false
    }
}
async function choose(row: Choice) {
    if (reference) {
        emit('type', row.id, row.name)
        return
    }
    const current = (controller = new AbortController())
    fetching.value = true
    try {
        const dataset = await fetchDataset(row.id, row.revision, current.signal)
        if (!current.signal.aborted) emit('dataset', dataset)
    } catch (e) {
        if (!current.signal.aborted) error.value = message(e)
    } finally {
        fetching.value = false
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => controller?.abort())
</script>
<style scoped>
.ont-picker-search {
    display: flex;
    gap: 10px;
    margin-bottom: 16px;
}
</style>
