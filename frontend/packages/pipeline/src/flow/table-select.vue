<template>
    <el-select
        :model-value="rule.tableId"
        filterable
        remote
        remote-show-suffix
        :remote-method="search"
        :loading="loading"
        placeholder="搜索数据源、库或表"
        aria-label="原始表"
        @change="select">
        <template #label>
            {{ rule.tableLabel || '已选原始表' }}
        </template>
        <el-option
            v-for="row in options"
            :key="row.id"
            :value="row.id"
            :label="label(row)"
            :disabled="!row.sourceEnabled">
            {{ label(row) }}{{ row.sourceEnabled ? '' : '（停用）' }}
        </el-option>
        <template #empty>
            <div class="ont-options-empty">
                {{ loading ? '查询中…' : error || '没有可选的原始表' }}
                <el-button
                    v-if="error"
                    link
                    @click="load(page)">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    重试
                </el-button>
            </div>
        </template>
        <template
            v-if="total > 20"
            #footer>
            <el-pagination
                :current-page="page"
                :page-size="20"
                :total="total"
                :disabled="loading"
                layout="prev, slot, next"
                @current-change="load">
                第 {{ page }} / {{ Math.ceil(total / 20) }} 页
            </el-pagination>
        </template>
    </el-select>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton, ElSelect, ElOption, ElPagination } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { fetchTables, type Rule } from './api'
import { useFlowRequest } from './use-flow-request'
const { rule } = defineProps<{ rule: Rule }>()
const emit = defineEmits<{
    change: [value: Partial<Rule>]
}>()
type Table = Awaited<ReturnType<typeof fetchTables>>['items'][number]
const { loading, error, requestLatest } = useFlowRequest()
const page = ref(1),
    total = ref(0),
    options = ref<Table[]>([])
let query = ''
const label = (row: Table) =>
    row.sourceName + ' / ' + row.schemaName + '.' + row.tableName
function search(value: string) {
    query = value.trim()
    void load(1)
}
async function load(target: number) {
    page.value = target
    const result = await requestLatest((signal) =>
        fetchTables(query, target, signal)
    )
    if (result || error.value) {
        options.value = result?.items ?? []
        total.value = result?.total ?? 0
    }
}
function select(value: string) {
    const row = options.value.find((item) => item.id === value)
    if (row)
        emit('change', {
            tableId: row.id,
            sourceId: row.sourceId,
            tableLabel: label(row).slice(0, 512),
            fields: [],
        })
}
</script>
<style scoped>
.ont-options-empty {
    padding: 12px;
    color: var(--el-text-color-regular);
}
</style>
