<template>
    <p v-if="!columns.length">没有匹配的列</p>
    <ont-data-table
        v-else-if="tab === 'fields'"
        :data="columns"
        row-key="name"
        size="small"
        height="100%">
        <el-table-column
            prop="name"
            label="列名"
            min-width="160" />
        <el-table-column
            prop="type"
            label="类型"
            min-width="140" />
        <el-table-column
            prop="origin"
            label="列来源"
            min-width="230"
            show-overflow-tooltip />
    </ont-data-table>
    <ont-data-table
        v-else
        :key="tab"
        :data="rows"
        row-key="index"
        size="small"
        height="100%"
        empty-text="暂无匹配样例">
        <el-table-column
            v-for="column in columns"
            :key="column.name"
            :label="column.name"
            min-width="150"
            show-overflow-tooltip>
            <template #default="{ row }">
                <i
                    v-if="row.values[column.position] === null"
                    class="ont-null">
                    空值
                </i>
                <template v-else>
                    {{ row.values[column.position] }}
                </template>
            </template>
        </el-table-column>
    </ont-data-table>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import type { Preview } from './api'
const { result, tab, search } = defineProps<{
    result: Preview
    tab: 'fields' | 'before' | 'sample'
    search: string
}>()
const columns = computed(() =>
    (tab === 'before' ? result.beforeFields : result.fields)
        .map((field, position) => ({ ...field, position }))
        .filter((field) =>
            field.name.toLowerCase().includes(search.trim().toLowerCase())
        )
)
const rows = computed(() =>
    (tab === 'before' ? result.beforeRows : result.rows).map(
        (values, index) => ({ values, index })
    )
)
</script>
<style scoped>
.ont-null,
p {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
p {
    text-align: center;
}
</style>
