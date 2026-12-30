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
                            <ont-field-type-icon
                                v-if="typeOf(name)"
                                :type="typeOf(name)"
                                decorative />
                            <span>{{ name }}</span>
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
import { OntDataTable, OntFieldTypeIcon } from '@ontoaxis/ui'
import {
    sampleData,
    fetchMetadata,
    connectionError,
    type Sample,
    type Metadata,
    type TableSource,
} from './api'

const { source, schema, table, fields } = defineProps<{
    source: TableSource
    schema: string
    table: string
    fields?: Metadata[]
}>()
const SampleColumn = ElTableColumn<{ index: number; values: string[] }>
const sample = ref<Sample>()
const loadedFields = ref<Metadata[]>([])
const error = ref('')
const types = computed(
    () =>
        new Map(
            (fields?.length ? fields : loadedFields.value).map((field) => [
                field.name,
                field.type,
            ])
        )
)
const typeOf = (name: string) => types.value.get(name) ?? ''
const rows = computed(
    () => sample.value?.rows.map((values, index) => ({ index, values })) ?? []
)

let request: AbortController | undefined
async function load() {
    request?.abort()
    const current = (request = new AbortController())
    error.value = ''
    sample.value = undefined
    loadedFields.value = []
    try {
        const [result, typed] = await Promise.all([
            sampleData(source, schema, table, current.signal),
            fields?.length
                ? Promise.resolve(fields)
                : fetchMetadata(source.id, current.signal, schema, table).catch(
                      () => []
                  ),
        ])
        if (current.signal.aborted) return
        sample.value = result
        loadedFields.value = typed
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
    display: block;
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
