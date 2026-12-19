<template>
    <ont-data-table
        :data="rows"
        size="small"
        empty-text="没有匹配的执行事件"
        @row-dblclick="emit('open', $event)">
        <column
            label="时间 (UTC+8)"
            width="180">
            <template #default="{ row }">
                {{ displayTime(row.at) }}.{{
                    new Date(row.at)
                        .getUTCMilliseconds()
                        .toString()
                        .padStart(3, '0')
                }}
            </template>
        </column>
        <column
            label="级别"
            width="85">
            <template #default="{ row }">
                <el-tag
                    :type="row.level === 'ERROR' ? 'danger' : 'info'"
                    size="small">
                    {{ row.level }}
                </el-tag>
            </template>
        </column>
        <column
            label="执行段类型"
            width="105">
            <template #default="{ row }">
                {{ resourceKinds.get(row.span.kind) ?? row.span.kind }}
            </template>
        </column>
        <column
            label="内容"
            min-width="250"
            show-overflow-tooltip>
            <template #default="{ row }">
                <button
                    class="ont-log-item"
                    @click="emit('open', row)">
                    <b>{{ events.get(row.event) ?? row.event }}</b>
                    · {{ displayName(row.span) }}
                </button>
            </template>
        </column>
        <column
            label="耗时"
            align="right"
            width="98">
            <template #default="{ row }">
                {{
                    row.event === 'STARTED'
                        ? '—'
                        : row.span.elapsedMs.toLocaleString() + ' ms'
                }}
            </template>
        </column>
        <column
            label="错误码"
            min-width="130"
            show-overflow-tooltip>
            <template #default="{ row }">
                <code v-if="row.event === 'FAILED'">
                    {{ row.span.errorCode || '—' }}
                </code>
            </template>
        </column>
        <column
            label="请求 ID"
            min-width="135"
            show-overflow-tooltip>
            <template #default="{ row }">
                {{ row.span.requestId || '—' }}
            </template>
        </column>
        <column
            label="Trace ID"
            min-width="145"
            prop="traceId"
            show-overflow-tooltip />
    </ont-data-table>
</template>
<script setup lang="ts">
import { ElTag, ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import type { ExecutionLog } from './api'
import { displayTime, displayName, resourceKinds } from './execution'
defineProps<{ rows: ExecutionLog[] }>()
const emit = defineEmits<{ open: [row: ExecutionLog] }>()
const Column = ElTableColumn<ExecutionLog>
const events = new Map([
    ['STARTED', '开始'],
    ['SUCCEEDED', '完成'],
    ['FAILED', '失败'],
])
</script>
<style scoped>
.ont-log-item {
    background: none;
    border: none;
    color: var(--el-color-primary);
    cursor: pointer;
    font: inherit;
    text-align: left;
    padding: 4px 0;
}
.ont-log-item:hover {
    text-decoration: underline;
}
code {
    color: var(--el-color-danger);
}
</style>
