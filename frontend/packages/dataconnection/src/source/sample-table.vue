<template>
    <div
        v-if="error"
        class="ont-list-error">
        <el-alert
            type="error"
            :title="error"
            :closable="false" />
        <el-button @click="load">重试</el-button>
    </div>
    <div
        v-else
        class="sample-preview">
        <p
            v-if="sample"
            class="sample-note">
            空值数和候选键仅依据本次
            {{ rows.length }} 行样例，实际主键以源库约束为准。
        </p>
        <div class="sample-grid">
            <ont-data-table
                height="100%"
                :data="rows"
                row-key="index"
                :empty-text="sample ? '暂无样例' : '正在读取样例…'">
                <el-table-column
                    type="index"
                    width="58" />
                <sample-column
                    v-for="(name, i) in sample?.columns"
                    :key="name"
                    :label="name"
                    min-width="150"
                    show-overflow-tooltip>
                    <template #header>
                        <div
                            class="sample-field"
                            :title="name">
                            {{ name }}
                        </div>
                        <div class="sample-stats">
                            <span>空值 {{ sample?.nullCounts[i] }}</span>
                            <span
                                v-if="sample?.keyCandidates.includes(name)"
                                class="candidate">
                                候选键
                            </span>
                        </div>
                    </template>
                    <template #default="{ row }">
                        {{ row.values[i] }}
                    </template>
                </sample-column>
            </ont-data-table>
        </div>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { ElAlert, ElButton, ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import {
    sampleData,
    connectionError,
    type Sample,
    type TableSource,
} from './api'

const { source, schema, table } = defineProps<{
    source: TableSource
    schema: string
    table: string
}>()
const SampleColumn = ElTableColumn<{ index: number; values: string[] }>
const sample = ref<Sample>()
const error = ref('')
const rows = computed(
    () => sample.value?.rows.map((values, index) => ({ index, values })) ?? []
)

let request: AbortController | undefined
async function load() {
    request?.abort()
    const current = (request = new AbortController())
    error.value = ''
    sample.value = undefined
    try {
        const result = await sampleData(source, schema, table, current.signal)
        if (!current.signal.aborted) sample.value = result
    } catch (reason) {
        if (!current.signal.aborted) error.value = connectionError(reason)
    }
}
watch(() => [source.id, source.version, schema, table], load, {
    immediate: true,
})
onBeforeUnmount(() => request?.abort())
</script>
<style scoped>
.sample-preview {
    display: flex;
    flex-direction: column;
    gap: 8px;
    height: 100%;
}
.sample-grid {
    flex: 1;
    min-height: 0;
}
.sample-field {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
.sample-stats,
.sample-note {
    margin: 0;
    color: var(--el-text-color-regular);
    font-size: var(--el-font-size-small);
    font-weight: 400;
    line-height: 1.5;
}
.sample-stats {
    display: flex;
    gap: 10px;
    margin-top: 4px;
}
.candidate {
    color: var(--el-color-primary);
}
</style>
