<template>
    <section class="ont-trace-view">
        <header>
            <el-tag
                v-if="spanId && !initial"
                type="warning"
                size="small">
                所选执行段不在当前可见范围
            </el-tag>
            <span>
                Trace ID
                <code>{{ trace.traceId }}</code>
            </span>
            <strong>{{ tree.duration.toLocaleString() }} ms</strong>
            <span>{{ tree.rows.length }} 个执行段</span>
            <span
                v-if="failures.length"
                class="ont-failed">
                {{ failures.length }} 个失败段
            </span>
            <el-tag
                v-if="trace.truncated"
                type="warning"
                size="small">
                链路已截断，仅展示已加载部分
            </el-tag>
        </header>
        <div class="ont-viewport">
            <section class="ont-trace-graph">
                <div class="ont-tools">
                    <el-input
                        v-model="keyword"
                        size="small"
                        aria-label="搜索调用链"
                        placeholder="名称、类型、请求 ID 或错误码"
                        clearable />
                    <el-checkbox
                        v-model="onlyFailed"
                        size="small">
                        仅失败
                    </el-checkbox>
                    <el-button
                        link
                        type="primary"
                        :disabled="!failures.length"
                        @click="nextFailure">
                        定位失败
                    </el-button>
                    <el-button
                        link
                        type="primary"
                        :disabled="!rows.length"
                        @click="slowest">
                        最慢步骤
                    </el-button>
                </div>
                <div
                    ref="timeline"
                    class="ont-timeline">
                    <div class="ont-axis">
                        <span>执行段</span>
                        <span class="ont-range">
                            <span>0</span>
                            <span>{{ Math.round(tree.duration / 2) }}</span>
                            <span>{{ tree.duration.toLocaleString() }} ms</span>
                        </span>
                        <span>耗时</span>
                    </div>
                    <div
                        v-for="row in rows"
                        :key="row.span.id"
                        class="ont-row"
                        :data-kind="row.span.kind"
                        :class="{
                            'ont-active': selection === row,
                            'ont-failed': row.span.status === 'FAILED',
                        }"
                        :style="{
                            '--ont-indent': Math.min(6, row.depth) * 12 + 'px',
                        }">
                        <button
                            v-if="row.hasChildren && !filtering"
                            class="ont-fold"
                            :aria-label="
                                (folded.has(row.span.id) ? '展开' : '收起') +
                                displayName(row.span)
                            "
                            :aria-expanded="!folded.has(row.span.id)"
                            @click="toggle(row.span.id)">
                            <ont-icon
                                :name="
                                    folded.has(row.span.id)
                                        ? 'lucide:chevron-right'
                                        : 'lucide:chevron-down'
                                " />
                        </button>
                        <button
                            class="ont-span"
                            :aria-pressed="selection === row"
                            :title="displayName(row.span)"
                            @click="selectedId = row.span.id">
                            <span class="ont-label">
                                <i aria-hidden="true" />
                                <span>{{ displayName(row.span) }}</span>
                                <small>
                                    {{
                                        resourceKinds.get(row.span.kind) ??
                                        row.span.kind
                                    }}
                                </small>
                            </span>
                            <span
                                class="ont-track"
                                aria-hidden="true">
                                <span
                                    :style="{
                                        left:
                                            Math.min(
                                                99,
                                                (100 * row.offset) / duration
                                            ) + '%',
                                        width:
                                            (100 * row.span.elapsedMs) /
                                                duration +
                                            '%',
                                    }"></span>
                            </span>
                            <span class="ont-elapsed">
                                <span
                                    v-if="row.span.status === 'FAILED'"
                                    aria-label="失败">
                                    !
                                </span>
                                {{ row.span.elapsedMs.toLocaleString() }} ms
                            </span>
                        </button>
                    </div>
                    <el-empty
                        v-if="!rows.length"
                        description="没有匹配的执行段"
                        :image-size="62" />
                </div>
            </section>
            <span-details
                v-if="selection"
                :key="selection.span.id"
                :span="selection.span"
                :parent="tree.byId.get(selection.span.parentId)"
                :offset="selection.offset"
                @parent="locate($event, true)"
                @inspect="emit('inspect', $event)"
                @lineage="(kind, id) => emit('lineage', kind, id)" />
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, onMounted, nextTick } from 'vue'
import { ElButton, ElCheckbox, ElInput, ElTag, ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import {
    type ExecutionTrace,
    type TraceTarget,
    type ExecutionSpan,
} from './api'
import { traceTree, displayName, resourceKinds } from './execution'
import SpanDetails from './span-details.vue'
const { trace, target, spanId } = defineProps<{
    spanId?: string
    trace: ExecutionTrace
    target: TraceTarget
}>()
const emit = defineEmits<{
    inspect: [span: ExecutionSpan]
    lineage: [kind: string, id: string]
}>()
const tree = traceTree(trace.spans)
const duration = Math.max(1, tree.duration)
const specific = target
const initial =
    typeof specific === 'string'
        ? tree.rows.find(({ span }) => span.id === spanId)
        : tree.rows.find(
              ({ span }) =>
                  span.kind === specific.kind &&
                  span.requestId === specific.requestId &&
                  span.resourceId === specific.resourceId
          )
const failures = tree.rows.filter((row) => row.span.status === 'FAILED')
const selectedId = ref((initial ?? failures[0] ?? tree.rows[0])?.span.id)
const timeline = ref<HTMLElement>()
const folded = ref(new Set<string>())
const keyword = ref('')
const onlyFailed = ref(false)
const filtering = computed(() => onlyFailed.value || !!keyword.value.trim())
const rows = computed(() => {
    const text = keyword.value.trim().toLowerCase()
    let hiddenDepth = Infinity
    return tree.rows.filter(({ span, depth }) => {
        if (filtering.value) {
            return (
                (!onlyFailed.value || span.status === 'FAILED') &&
                [
                    span.name,
                    span.id,
                    span.resourceId,
                    span.requestId,
                    span.kind,
                    resourceKinds.get(span.kind),
                    span.errorCode,
                ]
                    .join(' ')
                    .toLowerCase()
                    .includes(text)
            )
        }
        if (depth > hiddenDepth) return false
        hiddenDepth = folded.value.has(span.id) ? depth : Infinity
        return true
    })
})
const selection = computed(
    () =>
        rows.value.find((row) => row.span.id === selectedId.value) ??
        rows.value[0]
)
function toggle(id: string) {
    if (folded.value.has(id)) folded.value.delete(id)
    else folded.value.add(id)
}
function locate(span: ExecutionSpan, reset = false) {
    if (reset) {
        onlyFailed.value = false
        keyword.value = ''
    }
    let parent = tree.byId.get(span.parentId)
    while (parent) {
        folded.value.delete(parent.id)
        parent = tree.byId.get(parent.parentId)
    }
    selectedId.value = span.id
    void nextTick(scrollToSelected)
}
function scrollToSelected() {
    const selected = timeline.value?.querySelector<HTMLElement>(
        'button[aria-pressed="true"]'
    )
    selected?.scrollIntoView({ block: 'nearest', inline: 'nearest' })
}
function nextFailure() {
    const index = failures.findIndex((row) => row === selection.value)
    const next = failures[(index + 1) % failures.length]
    if (next) locate(next.span, true)
}
function slowest() {
    const candidates = rows.value.filter((row) => !row.hasChildren)
    const slow = (candidates.length ? candidates : rows.value).reduce((a, b) =>
        a.span.elapsedMs >= b.span.elapsedMs ? a : b
    )
    locate(slow.span)
}
onMounted(scrollToSelected)
</script>
<style scoped>
.ont-trace-view {
    height: 100%;
    display: flex;
    flex-direction: column;
    gap: 12px;
    font-size: 13px;
    font-variant-numeric: tabular-nums;
}
header,
.ont-tools {
    display: flex;
    align-items: center;
    gap: 10px 18px;
    flex-wrap: wrap;
}
header span {
    overflow-wrap: anywhere;
}
header code {
    font-size: 12px;
    user-select: all;
    color: var(--el-text-color-regular);
}
header strong {
    font-size: 16px;
}
.ont-viewport {
    min-height: 0;
    flex: 1;
    display: grid;
    grid-template-columns: minmax(0, 1fr) clamp(284px, 26vw, 350px);
    grid-template-rows: minmax(0, 1fr);
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    overflow: hidden;
}
.ont-trace-graph {
    min-width: 0;
    min-height: 0;
    display: flex;
    flex-direction: column;
}
.ont-tools {
    padding: 12px;
}
.ont-tools .el-input {
    flex: 1 1 200px;
}
.ont-tools button {
    margin: 0;
}
.ont-timeline {
    min-height: 0;
    flex: 1;
    overflow: auto;
    scroll-padding-top: 34px;
    --ont-columns: minmax(0, 42%) minmax(0, 1fr) 100px;
}
.ont-axis,
.ont-span {
    display: grid;
    grid-template-columns: var(--ont-columns);
    align-items: center;
    text-align: left;
    padding: 0 12px;
    box-sizing: border-box;
    color: inherit;
    font: inherit;
}
.ont-axis {
    position: sticky;
    top: 0;
    background: var(--el-fill-color-light);
    height: 34px;
    z-index: 1;
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-axis > span:last-child,
.ont-elapsed {
    text-align: right;
}
.ont-range {
    display: flex;
    justify-content: space-between;
}
.ont-row {
    position: relative;
    --ont-category: var(--el-color-primary);
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-row[data-kind='AGENT'] {
    --ont-category: var(--el-color-success);
}
.ont-row[data-kind='ACTION'] {
    --ont-category: var(--el-color-warning);
}
.ont-row[data-kind='AUTOMATION'] {
    --ont-category: #159eae;
}
.ont-row[data-kind='AI_LOGIC'] {
    --ont-category: #9463df;
}
.ont-row[data-kind='FUNCTION'] {
    --ont-category: #cb63a2;
}
.ont-row[data-kind='MODEL'] {
    --ont-category: #778093;
}
.ont-row:hover {
    background: var(--el-fill-color-lighter);
}
.ont-row.ont-active {
    background: var(--el-color-primary-light-9);
    box-shadow: inset 3px 0 var(--el-color-primary);
}
.ont-span,
.ont-fold {
    border: 0;
    cursor: pointer;
    background: transparent;
}
.ont-fold {
    position: absolute;
    left: calc(8px + var(--ont-indent));
    top: 7px;
    display: grid;
    place-items: center;
    width: 22px;
    height: 26px;
    color: inherit;
    padding: 0;
}
.ont-fold:hover {
    background: var(--el-fill-color);
    border-radius: 4px;
}
.ont-span {
    width: 100%;
    height: 40px;
}
.ont-label {
    display: flex;
    align-items: center;
    gap: 6px;
    min-width: 0;
    padding-left: calc(20px + var(--ont-indent));
    padding-right: 8px;
}
.ont-label span {
    white-space: nowrap;
    text-overflow: ellipsis;
    overflow: hidden;
}
.ont-label i {
    display: block;
    width: 8px;
    height: 8px;
    flex: none;
    background: var(--ont-category);
    border-radius: 2px;
}
.ont-label small {
    font-size: 11px;
    color: var(--el-text-color-secondary);
    white-space: nowrap;
}
.ont-track {
    height: 100%;
    position: relative;
    overflow: hidden;
    background: linear-gradient(
            to right,
            var(--el-border-color-light) 1px,
            transparent 1px
        )
        0/25% 100%;
}
.ont-track span {
    position: absolute;
    top: 14px;
    height: 12px;
    min-width: 3px;
    background: var(--ont-category);
    border-radius: 3px;
}
.ont-failed,
.ont-failed .ont-elapsed {
    color: var(--el-color-danger);
}
.ont-failed .ont-track span {
    background: var(--el-color-danger);
}
@media (max-width: 1080px) {
    .ont-label small {
        display: none;
    }
}
@media (max-width: 880px) {
    .ont-viewport {
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: minmax(0, 3fr) minmax(0, 2fr);
    }
    .ont-viewport:not(:has(aside)) {
        grid-template-rows: minmax(0, 1fr);
    }
    .ont-timeline {
        --ont-columns: minmax(0, 48%) minmax(0, 1fr) 78px;
        font-size: 12px;
    }
    .ont-range span:nth-child(2) {
        display: none;
    }
    .ont-tools {
        padding: 6px;
        gap: 4px 12px;
    }
    .ont-label {
        padding-left: calc(18px + var(--ont-indent) / 2);
    }
    .ont-fold {
        left: calc(6px + var(--ont-indent) / 2);
    }
    .ont-axis,
    .ont-span {
        padding: 0 6px;
    }
    header {
        gap: 4px 12px;
    }
}
</style>
