<template>
    <ont-list-page
        title="AIP Observability"
        :description="hints[mode]"
        :loading="loading"
        :error="error"
        :total="mode === 'performance' ? undefined : data?.total"
        :page="page"
        @page-change="load"
        @retry="load(page)">
        <template #filters>
            <observation-mode
                @refresh="load(page)"
                :mode="mode"
                @change="switchMode" />
            <form
                class="ont-query"
                @submit.prevent="search">
                <el-input
                    v-model="filters.keyword"
                    :aria-label="'搜索' + views[mode]"
                    placeholder="名称、Trace ID、请求 ID 或错误码"
                    maxlength="128"
                    clearable />
                <el-select
                    v-model="filters.kind"
                    aria-label="执行段类型"
                    placeholder="全部类型"
                    @change="search">
                    <el-option
                        value=""
                        label="全部类型" />
                    <el-option
                        v-for="[kind, label] in resourceKinds"
                        :key="kind"
                        :value="kind"
                        :label="label" />
                </el-select>
                <el-select
                    v-if="mode === 'chains'"
                    v-model="filters.status"
                    aria-label="执行段状态"
                    placeholder="全部状态"
                    @change="search">
                    <el-option
                        value=""
                        label="全部状态" />
                    <el-option
                        v-for="[status, label] in stateLabels"
                        :key="status"
                        :value="status"
                        :label="label" />
                </el-select>
                <el-select
                    v-if="mode === 'logs'"
                    v-model="filters.level"
                    aria-label="日志级别"
                    placeholder="全部级别"
                    @change="search">
                    <el-option
                        value=""
                        label="全部级别" />
                    <el-option
                        value="INFO"
                        label="INFO" />
                    <el-option
                        value="ERROR"
                        label="ERROR" />
                </el-select>
                <el-select
                    v-model="filters.days"
                    aria-label="时间范围"
                    @change="search">
                    <el-option
                        v-for="n in [1, 7, 14, 30]"
                        :key="n"
                        :value="String(n)"
                        :label="'最近 ' + n + ' 天'" />
                </el-select>
                <el-button
                    type="primary"
                    native-type="submit">
                    <ont-icon name="lucide:search" />
                    查询
                </el-button>
                <el-button @click="reset">重置</el-button>
            </form>
        </template>

        <template v-if="data && 'models' in data">
            <execution-log-table
                v-if="mode === 'logs'"
                :rows="data.items"
                @open="openLog" />
            <execution-performance
                v-else
                :data="data"
                :rates="rates"
                @change="(model, value) => rates.set(model, value)"
                @open="open"
                @logs="inspectErrors" />
        </template>
        <ont-data-table
            v-else-if="data"
            :data="data.items"
            size="small"
            empty-text="没有匹配的调用链路"
            @row-dblclick="open">
            <column
                label="开始时间 (UTC+8)"
                width="165">
                <template #default="{ row }">
                    {{ displayTime(row.startedAt) }}
                </template>
            </column>
            <column
                label="入口资源"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="open(row)">
                        {{ displayName(row.root) }}
                    </el-button>
                </template>
            </column>
            <column
                label="入口类型"
                width="110">
                <template #default="{ row }">
                    {{ resourceKinds.get(row.root.kind) ?? row.root.kind }}
                </template>
            </column>
            <column
                label="链路状态"
                width="96">
                <template #default="{ row }">
                    <el-tag
                        :type="stateType(row.status)"
                        size="small">
                        {{
                            row.status === 'FAILED'
                                ? '曾失败'
                                : row.status === 'SUCCEEDED'
                                  ? '无异常'
                                  : (stateLabels.get(row.status) ?? row.status)
                        }}
                    </el-tag>
                </template>
            </column>
            <column
                label="耗时"
                align="right"
                width="105">
                <template #default="{ row }">
                    {{ row.elapsedMs.toLocaleString() }} ms
                </template>
            </column>
            <column
                label="执行段"
                align="right"
                width="80"
                prop="spanCount" />
            <column
                label="失败段"
                align="right"
                width="80">
                <template #default="{ row }">
                    <span :class="{ 'ont-failed': row.failures }">
                        {{ row.failures }}
                    </span>
                </template>
            </column>
            <column
                label="Trace ID"
                min-width="176"
                show-overflow-tooltip
                prop="traceId" />
            <column
                label="操作"
                fixed="right"
                width="118">
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="open(row)">
                        查看链路
                    </el-button>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <execution-dialog
                v-if="activeId"
                :target="activeId"
                :span-id="activeSpan"
                @close="close"
                @lineage="(kind, id) => emit('lineage', kind, id)" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { onScopeDispose, ref, shallowRef, watch, reactive } from 'vue'
import {
    ElTableColumn,
    ElInput,
    ElSelect,
    ElOption,
    ElTag,
    ElButton,
} from 'element-plus'
import { OntListPage, OntIcon, OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchExecutionChains,
    fetchExecutionLogs,
    type ExecutionLog,
    type ExecutionLogs,
    type ExecutionError,
    type ExecutionChain,
    type ExecutionPage,
} from './api'
import {
    displayName,
    displayTime,
    resourceKinds,
    stateType,
    views,
    type ObservationModeKey,
    stateLabels,
} from './execution'
import ExecutionDialog from './execution-dialog.vue'
import ObservationMode from './observation-mode.vue'
import ExecutionLogTable from './execution-log-table.vue'
import ExecutionPerformance from './execution-performance.vue'
import type { ModelRate } from './cost'
const { initialId, mode } = defineProps<{
    initialId?: string
    mode: Exclude<ObservationModeKey, 'history'>
}>()
const hints = {
    chains: '全链路 · 按可见执行段筛选。状态反映执行尝试，审批等待与重试结果请查看业务记录。',
    logs: '服务日志 · 按已记录的执行段展示开始、完成和失败事件。点击内容查看对应调用链。',
    performance:
        '性能分析 · 汇总可见执行段的异常和模型用量。日志级别仅筛选服务日志明细。',
}
const rates = reactive(new Map<string, ModelRate>())
const activeSpan = ref<string>()

const emit = defineEmits<{
    change: [mode: ObservationModeKey]
    lineage: [kind: string, id: string]
}>()
const Column = ElTableColumn<ExecutionChain>
const defaults = { level: '', kind: '', status: '', days: '7', keyword: '' }
const filters = ref({ ...defaults })
const activeId = ref(initialId)
const loading = ref(false)
const page = ref(1)
const error = ref('')
const data = shallowRef<ExecutionPage | ExecutionLogs>()
let applied = defaults
let active: AbortController | undefined
function open(chain: Pick<ExecutionChain, 'traceId'>) {
    activeId.value = chain.traceId
}
function openLog(log: ExecutionLog) {
    activeSpan.value = log.span.id
    open(log)
}
function close() {
    activeId.value = undefined
    activeSpan.value = undefined
}
function switchMode(key: ObservationModeKey) {
    filters.value =
        key === 'chains' || mode === 'chains'
            ? { ...defaults }
            : { ...applied, level: '' }
    emit('change', key)
}
function inspectErrors(group: ExecutionError) {
    filters.value = {
        ...defaults,
        days: applied.days,
        kind: group.kind,
        level: 'ERROR',
        keyword: group.code,
    }
    emit('change', 'logs')
}
watch(
    () => mode,
    () => {
        close()
        data.value = undefined
        search()
    }
)
function search() {
    applied = { ...filters.value, keyword: filters.value.keyword.trim() }
    void load(1)
}
function reset() {
    filters.value = { ...defaults }
    search()
}
async function load(next: number) {
    active?.abort()
    active = new AbortController()
    const { signal } = active
    loading.value = true
    error.value = ''
    page.value = next
    try {
        const { keyword, kind, days, status, level } = applied
        const result =
            mode === 'chains'
                ? await fetchExecutionChains(
                      { keyword, kind, days, status },
                      next,
                      signal
                  )
                : await fetchExecutionLogs(
                      { keyword, kind, days, level },
                      next,
                      signal
                  )
        if (signal.aborted) return
        if (!result.items.length && next > 1)
            return void load(Math.max(1, Math.ceil(result.total / 20)))
        data.value = result
    } catch (e) {
        if (signal.aborted) return
        data.value = undefined
        error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => active?.abort())
void load(1)
</script>
<style scoped>
.ont-query {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    width: 100%;
    gap: 10px;
}
.ont-query .el-input {
    flex: 1 1 260px;
    min-width: 140px;
}
.ont-query .el-select {
    width: 134px;
}
.ont-query .el-button + .el-button {
    margin-left: 0;
}
.ont-failed {
    color: var(--el-color-danger);
    font-weight: 600;
}
</style>
