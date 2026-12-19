<template>
    <aside
        class="ont-span-detail"
        aria-label="执行段详情">
        <header>
            执行段详情
            <el-tag
                :type="stateType(span.status)"
                size="small">
                {{ stateLabels.get(span.status) ?? span.status }}
            </el-tag>
        </header>
        <h3>{{ displayName(span) }}</h3>
        <el-alert
            v-if="span.errorCode"
            :title="span.errorCode"
            type="error"
            :closable="false" />
        <dl>
            <dt>类型</dt>
            <dd>{{ resourceKinds.get(span.kind) ?? span.kind }}</dd>
            <template v-if="span.release > 0 || aip">
                <dt>版本</dt>
                <dd>{{ span.release ? 'V' + span.release : '草稿' }}</dd>
            </template>
            <dt>开始时间</dt>
            <dd>{{ displayTime(span.startedAt) }} (UTC+8)</dd>
            <dt>开始偏移</dt>
            <dd>+{{ offset.toLocaleString() }} ms</dd>
            <dt>耗时</dt>
            <dd>{{ span.elapsedMs.toLocaleString() }} ms</dd>
            <template v-if="parent">
                <dt>父执行段</dt>
                <dd>
                    <button
                        class="ont-parent"
                        @click="emit('parent', parent)">
                        {{ displayName(parent) }}
                    </button>
                </dd>
            </template>
            <template v-if="span.requestId">
                <dt>请求 ID</dt>
                <dd>
                    <code>{{ span.requestId }}</code>
                </dd>
            </template>
            <dt>执行段 ID</dt>
            <dd>
                <code>{{ span.id }}</code>
            </dd>
            <template v-if="span.resourceId">
                <dt>资源 ID</dt>
                <dd>
                    <code>{{ span.resourceId }}</code>
                </dd>
            </template>
        </dl>
        <footer>
            <el-button
                v-if="source"
                type="primary"
                link
                @click="emit('inspect', source)">
                {{
                    span.kind === 'MODEL'
                        ? '查看调用方 Trace'
                        : '查看原始 Trace'
                }}
            </el-button>
            <el-button
                v-if="
                    can('lineage:graph:read') &&
                    span.resourceId &&
                    resourceKinds.has(span.kind) &&
                    span.kind !== 'MODEL'
                "
                type="primary"
                link
                @click="emit('lineage', span.kind, span.resourceId)">
                工作流血缘
                <ont-icon name="lucide:external-link" />
            </el-button>
        </footer>
    </aside>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElTag, ElAlert, ElButton } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import { type ExecutionSpan } from './api'
import {
    displayName,
    displayTime,
    resourceKinds,
    stateLabels,
    stateType,
} from './execution'
const { span, parent, offset } = defineProps<{
    span: ExecutionSpan
    parent?: ExecutionSpan
    offset: number
}>()
const emit = defineEmits<{
    parent: [span: ExecutionSpan]
    inspect: [span: ExecutionSpan]
    lineage: [kind: string, id: string]
}>()
const { can } = usePermissions()
const aip = computed(() => span.kind === 'AGENT' || span.kind === 'AI_LOGIC')
const source = computed(() => {
    const origin = span.kind === 'MODEL' ? parent : span
    if (!origin?.requestId || !origin.resourceId) return
    if (origin.kind === 'AGENT' && can('aip:agent:read')) return origin
    if (origin.kind === 'AI_LOGIC' && can('aip:logic:read')) return origin
})
</script>
<style scoped>
.ont-span-detail {
    min-width: 0;
    overflow: auto;
    overflow-wrap: anywhere;
    padding: 16px;
    border-left: 1px solid var(--el-border-color-light);
    font-size: 13px;
}
header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-weight: 600;
}
h3 {
    margin: 16px 0;
    font-size: 16px;
    color: var(--el-text-color-primary);
}
dl {
    display: grid;
    grid-template-columns: 5em minmax(0, 1fr);
    gap: 14px 8px;
    line-height: 1.5;
}
dt {
    color: var(--el-text-color-secondary);
}
dd {
    margin: 0;
    font-variant-numeric: tabular-nums;
}
code {
    font-size: 12px;
    user-select: all;
}
.ont-parent {
    font: inherit;
    text-align: left;
    color: var(--el-color-primary);
    padding: 0;
    border: 0;
    cursor: pointer;
    overflow-wrap: anywhere;
    background: transparent;
}
footer {
    display: flex;
    gap: 10px;
    flex-wrap: wrap;
    margin-top: 16px;
}
footer button {
    margin: 0;
}
@media (max-width: 880px) {
    .ont-span-detail {
        border-left: 0;
        border-top: 1px solid var(--el-border-color-light);
        padding: 10px;
    }
}
</style>
