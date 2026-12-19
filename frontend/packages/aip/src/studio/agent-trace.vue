<template>
    <section
        aria-label="执行链路"
        class="ont-trace">
        <div
            v-if="!requestId"
            class="ont-empty">
            此历史记录未保留执行链路。
        </div>
        <el-skeleton
            v-else-if="loading"
            :rows="5"
            animated />
        <el-alert
            v-else-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="load">
                重试
            </el-button>
        </el-alert>
        <template v-else-if="trace">
            <header>
                <strong>Trace</strong>
                <el-tag
                    size="small"
                    :type="
                        trace.status === 'FAILED'
                            ? 'danger'
                            : trace.status === 'SUCCEEDED'
                              ? 'success'
                              : 'info'
                    ">
                    {{ status(trace.status) }}
                </el-tag>
                <span>
                    {{
                        trace.release
                            ? 'V' + trace.release
                            : logic
                              ? '试跑'
                              : '试聊'
                    }}
                </span>
                <code>{{ trace.requestId }}</code>
                <el-button
                    link
                    type="primary"
                    @click="load">
                    刷新
                </el-button>
            </header>
            <div
                v-if="!trace.spans.length"
                class="ont-empty">
                {{
                    trace.status === 'RUNNING'
                        ? '本次请求仍在运行，完成后可刷新查看。'
                        : '此记录没有可用的执行链路。'
                }}
            </div>
            <template v-else>
                <div class="ont-stats">
                    <span>
                        总耗时
                        <b>{{ trace.elapsedMs }} ms</b>
                    </span>
                    <span>
                        执行段
                        <b>{{ trace.spans.length }}</b>
                    </span>
                    <span>
                        模型调用
                        <b>{{ models.length }}</b>
                    </span>
                    <span>
                        输入 Token
                        <b>{{ tokens('inputTokens') }}</b>
                    </span>
                    <span>
                        输出 Token
                        <b>{{ tokens('outputTokens') }}</b>
                    </span>
                </div>
                <div class="ont-explorer">
                    <div class="ont-main">
                        <div class="ont-filters">
                            <el-input
                                v-model="query"
                                size="small"
                                clearable
                                aria-label="搜索执行段"
                                placeholder="搜索名称、类型或错误码" />
                            <el-checkbox
                                v-model="onlyFailed"
                                size="small">
                                仅失败
                            </el-checkbox>
                            <el-button
                                link
                                type="primary"
                                :disabled="!rows.length"
                                @click="selectSlowest">
                                最慢步骤
                            </el-button>
                        </div>
                        <div
                            ref="timeline"
                            class="ont-timeline">
                            <div class="ont-axis">
                                <span>执行段</span>
                                <span class="ont-ticks">
                                    <span>0</span>
                                    <span>
                                        {{ Math.round(trace.elapsedMs / 2) }}
                                    </span>
                                    <span>{{ trace.elapsedMs }} ms</span>
                                </span>
                                <span>耗时</span>
                            </div>
                            <button
                                v-for="{ span, depth } in rows"
                                :key="span.id"
                                type="button"
                                class="ont-row"
                                :class="{
                                    'ont-failed': span.status === 'FAILED',
                                }"
                                :style="{ '--accent': color(span) }"
                                :aria-pressed="selected?.id === span.id"
                                @click="active = span.id">
                                <span
                                    class="ont-label"
                                    :style="{
                                        paddingInlineStart:
                                            Math.min(4, depth) * 13 + 'px',
                                    }"
                                    :title="span.name">
                                    <span
                                        v-if="depth"
                                        aria-hidden="true">
                                        └
                                    </span>
                                    <i />
                                    <span>{{ span.name }}</span>
                                    <em v-if="span.status === 'FAILED'">
                                        失败
                                    </em>
                                </span>
                                <span
                                    class="ont-track"
                                    aria-hidden="true">
                                    <span
                                        :style="{
                                            left:
                                                Math.min(
                                                    99.5,
                                                    (100 * span.startMs) /
                                                        duration
                                                ) + '%',
                                            width:
                                                (100 * span.elapsedMs) /
                                                    duration +
                                                '%',
                                        }" />
                                </span>
                                <span>{{ span.elapsedMs }} ms</span>
                            </button>
                            <div
                                v-if="!rows.length"
                                class="ont-empty">
                                没有匹配的执行段
                            </div>
                        </div>
                    </div>
                    <aside
                        v-if="selected"
                        aria-label="执行段详情">
                        <small>执行段详情 · #{{ selected.id }}</small>
                        <h4>{{ selected.name }}</h4>
                        <el-tag
                            size="small"
                            :type="
                                selected.status === 'FAILED'
                                    ? 'danger'
                                    : 'success'
                            ">
                            {{ status(selected.status) }}
                        </el-tag>
                        <el-alert
                            v-if="selected.errorCode"
                            :title="selected.errorCode"
                            type="error"
                            :closable="false" />
                        <dl>
                            <dt>类型</dt>
                            <dd>
                                {{ labels[selected.kind] || selected.kind }}
                            </dd>
                            <dt v-if="parent">父段</dt>
                            <dd v-if="parent">
                                <el-button
                                    type="primary"
                                    link
                                    @click="goParent(parent.id)">
                                    #{{ parent.id }} {{ parent.name }}
                                </el-button>
                            </dd>
                            <dt>开始偏移</dt>
                            <dd>+{{ selected.startMs }} ms</dd>
                            <dt>耗时</dt>
                            <dd>{{ selected.elapsedMs }} ms</dd>
                            <template v-if="selected.kind === 'MODEL'">
                                <dt>输入 Token</dt>
                                <dd>{{ selected.inputTokens ?? '未报告' }}</dd>
                                <dt>输出 Token</dt>
                                <dd>{{ selected.outputTokens ?? '未报告' }}</dd>
                            </template>
                            <template v-if="selected.page">
                                <dt>PDF 页码</dt>
                                <dd>第 {{ selected.page }} 页</dd>
                            </template>
                        </dl>
                        <h5>输入参数</h5>
                        <div class="ont-inputs">
                            <code
                                v-for="name in selected.inputs"
                                :key="name">
                                {{ name }}
                            </code>
                            <span v-if="!selected.inputs.length">无记录</span>
                        </div>
                        <h5>输出摘要</h5>
                        <p>{{ selected.output || '无记录' }}</p>
                        <small>
                            仅记录参数名和输出摘要。父段耗时包含子段。
                        </small>
                    </aside>
                </div>
            </template>
        </template>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, watch, onScopeDispose } from 'vue'
import {
    ElButton,
    ElInput,
    ElCheckbox,
    ElTag,
    ElSkeleton,
    ElAlert,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { getTrace, type Trace, type Span } from './run-api'
const props = defineProps<{
    agentId: string
    requestId: string
    logic?: boolean
}>()
const trace = shallowRef<Trace>(),
    loading = ref(false),
    error = ref(''),
    query = ref(''),
    onlyFailed = ref(false),
    active = ref(0)
const labels: Record<string, string> = {
    AI_LOGIC: 'AI 函数',
    VARIABLE: '创建变量',
    CONDITION: '条件选择',
    LLM: '使用模型',
    OUTPUT: '函数输出',
    AGENT: '助手',
    CONTEXT: '检索上下文',
    MODEL_SETUP: '模型连接',
    MODEL: '模型请求',
    DELIVERY: '交付复核',
    CHECK: '权限检查',
    ROUND: '对话轮次',
    WIKI: '知识检索',
    OBJECT_SET: '对象集合',
    OBJECT: '对象查询',
    LINK: '关联查询',
    FUNCTION: '函数',
    CONTEXT_FUNCTION: '上下文函数',
    CLARIFY: '追问',
    ACTION: '动作建议',
    STATE: '状态更新',
}
const duration = computed(() => Math.max(1, trace.value?.elapsedMs ?? 0))
const models = computed(
    () =>
        trace.value?.spans.filter(
            (span) =>
                span.kind === 'MODEL' &&
                !['AGENT_INPUT', 'MODEL_INPUT', 'MODEL_BUDGET'].includes(
                    span.errorCode
                )
        ) ?? []
)
function tokens(key: 'inputTokens' | 'outputTokens') {
    if (!models.value.length) return '—'
    if (models.value.some((span) => span[key] == null)) return '未报告'
    return models.value
        .reduce((sum, span) => sum + (span[key] ?? 0), 0)
        .toLocaleString()
}
function status(value: string) {
    return value === 'FAILED'
        ? '失败'
        : value === 'SUCCEEDED'
          ? '已完成'
          : '运行中'
}
function color(span: Span) {
    if (span.status === 'FAILED') return 'var(--el-color-danger)'
    if (span.kind === 'MODEL') return '#9072df'
    if (
        ['CONTEXT', 'WIKI', 'OBJECT_SET', 'CONTEXT_FUNCTION'].includes(
            span.kind
        )
    )
        return '#0a9c92'
    if (['AGENT', 'ROUND'].includes(span.kind)) return 'var(--el-color-primary)'
    if (['CHECK', 'DELIVERY', 'MODEL_SETUP'].includes(span.kind))
        return 'var(--el-text-color-secondary)'
    return 'var(--el-color-warning)'
}
const rows = computed(() => {
    const term = query.value.toLowerCase().trim()
    const depths = new Map<number, number>()
    return (trace.value?.spans ?? [])
        .map((span) => {
            const depth = span.parentId
                ? (depths.get(span.parentId) ?? 0) + 1
                : 0
            depths.set(span.id, depth)
            return { span, depth }
        })
        .filter(
            ({ span }) =>
                (!onlyFailed.value || span.status === 'FAILED') &&
                [
                    span.name,
                    span.kind,
                    labels[span.kind] || '',
                    span.errorCode,
                ].some((text) => text.toLowerCase().includes(term))
        )
})
const selected = computed(
    () =>
        rows.value.find((row) => row.span.id === active.value)?.span ??
        rows.value[0]?.span
)
const parent = computed(() =>
    trace.value?.spans.find((span) => span.id === selected.value?.parentId)
)
const timeline = ref<HTMLElement>()
// 首次选中深层失败段、跳转父段及定位最慢步骤时，只滚动时间轴自身。
watch(
    selected,
    () => {
        const list = timeline.value
        const row = list?.querySelector<HTMLElement>(
            'button[aria-pressed="true"]'
        )
        if (!list || !row) return
        const delta =
            row.getBoundingClientRect().top - list.getBoundingClientRect().top
        if (delta < 34 || delta + row.clientHeight > list.clientHeight)
            list.scrollTop += delta - list.clientHeight / 2
    },
    { flush: 'post' }
)
function goParent(id: number) {
    query.value = ''
    onlyFailed.value = false
    active.value = id
}
function selectSlowest() {
    const parents = new Set(trace.value?.spans.map((span) => span.parentId))
    const leaves = rows.value.filter((row) => !parents.has(row.span.id))
    const list = leaves.length ? leaves : rows.value
    if (list.length)
        active.value = list.reduce((a, b) =>
            a.span.elapsedMs >= b.span.elapsedMs ? a : b
        ).span.id
}
let request: AbortController | undefined
async function load() {
    request?.abort()
    trace.value = undefined
    error.value = ''
    loading.value = false
    if (!props.requestId) return
    const controller = (request = new AbortController())
    loading.value = true
    try {
        const data = await getTrace(
            props.agentId,
            props.requestId,
            controller.signal,
            props.logic
        )
        if (controller.signal.aborted) return
        trace.value = data
        const failure = [...data.spans]
            .reverse()
            .find((span) => span.status === 'FAILED')
        if (failure) active.value = failure.id
        else selectSlowest()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
watch(
    () => [props.agentId, props.requestId, props.logic],
    () => {
        query.value = ''
        onlyFailed.value = false
        void load()
    },
    { immediate: true }
)
onScopeDispose(() => request?.abort())
</script>
<style scoped>
.ont-trace {
    container-type: inline-size;
    font-size: 13px;
    color: var(--el-text-color-regular);
    min-width: 0;
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
}
header,
.ont-stats,
.ont-filters,
.ont-inputs {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
}
header code,
.ont-inputs code {
    font-size: 12px;
    background: var(--el-fill-color-light);
    padding: 3px 6px;
    border-radius: 4px;
}
header .el-button {
    margin-inline-start: auto;
}
.ont-stats {
    margin: 12px 0;
    gap: 8px 22px;
}
.ont-stats b {
    margin-left: 5px;
    color: var(--el-text-color-primary);
}
.ont-explorer {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(230px, 27%);
    border: 1px solid var(--el-border-color);
    border-radius: 6px;
    overflow: hidden;
}
.ont-main {
    min-width: 0;
}
.ont-filters {
    padding: 10px 12px;
}
.ont-filters .el-input {
    flex: 1;
    min-width: 144px;
}
.ont-timeline {
    max-height: min(48dvh, 540px);
    overflow: auto;
    min-height: min(260px, 35dvh);
}
.ont-axis,
.ont-row {
    display: grid;
    grid-template-columns: minmax(140px, 37%) minmax(135px, 1fr) 74px;
    gap: 10px;
    align-items: center;
    padding: 0 12px;
    text-align: right;
    box-sizing: border-box;
    width: 100%;
    min-width: 400px;
    font-size: 12px;
}
.ont-axis {
    background: var(--el-fill-color-light);
    height: 34px;
    position: sticky;
    top: 0;
    z-index: 1;
}
.ont-axis > span:first-child {
    text-align: left;
}
.ont-ticks {
    display: flex;
    justify-content: space-between;
}
.ont-row {
    height: 39px;
    background: var(--el-bg-color);
    color: inherit;
    cursor: pointer;
    border: 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
    font-family: inherit;
}
.ont-row:hover {
    background: var(--el-fill-color-light);
}
.ont-row[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    box-shadow: inset 3px 0 var(--el-color-primary);
}
.ont-row:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: -2px;
}
.ont-label {
    display: flex;
    align-items: center;
    gap: 6px;
    min-width: 0;
    text-align: left;
}
.ont-label i {
    width: 8px;
    height: 8px;
    border-radius: 2px;
    background: var(--accent);
    flex: none;
}
.ont-label span:last-of-type {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
.ont-label em {
    font-style: normal;
    color: var(--el-color-danger);
    flex: none;
}
.ont-track {
    position: relative;
    height: 100%;
    background: linear-gradient(
            to right,
            var(--el-border-color-lighter) 1px,
            transparent 1px
        )
        0 0/25% 100%;
    overflow: hidden;
}
.ont-track > span {
    position: absolute;
    top: 14px;
    height: 10px;
    min-width: 3px;
    background: var(--accent);
    border-radius: 2px;
}
aside {
    padding: 14px;
    border-left: 1px solid var(--el-border-color);
    max-height: min(55dvh, 610px);
    overflow: auto;
}
h4 {
    font-size: 15px;
    margin: 5px 0 9px;
}
h5 {
    margin: 15px 0 6px;
    font-size: 13px;
}
small {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
dl {
    display: grid;
    grid-template-columns: 80px minmax(0, 1fr);
    gap: 8px;
}
dd {
    margin: 0;
}
dd .el-button {
    white-space: normal;
    text-align: left;
    height: auto;
    max-width: 100%;
}
.ont-inputs {
    gap: 5px;
}
.ont-empty {
    padding: 44px 12px;
    text-align: center;
}
@container (max-width:750px) {
    .ont-explorer {
        grid-template-columns: minmax(0, 1fr);
    }
    aside {
        border-left: 0;
        border-top: 1px solid var(--el-border-color);
        max-height: none;
    }
    .ont-timeline {
        min-height: 0;
        max-height: 33dvh;
    }
}
@container (max-width:460px) {
    .ont-axis,
    .ont-row {
        min-width: 0;
        grid-template-columns: minmax(0, 1.4fr) minmax(70px, 1fr) 54px;
        padding: 0 8px;
        gap: 5px;
        font-size: 11px;
    }
    .ont-ticks span:nth-child(2) {
        display: none;
    }
    .ont-label {
        gap: 4px;
    }
    .ont-filters .el-input {
        flex-basis: 100%;
    }
}
</style>
