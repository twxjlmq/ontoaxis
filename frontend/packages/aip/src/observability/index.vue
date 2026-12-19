<template>
    <execution-list
        v-if="mode !== 'history'"
        :mode="mode"
        :initial-id="initialTrace"
        @change="switchMode"
        @lineage="(kind, id) => emit('lineage', kind, id)" />
    <ont-list-page
        v-else
        title="AIP Observability"
        description="执行历史与性能 · 选择一条运行记录查看调用链路、模型请求和错误。"
        :loading="loading"
        :error="error"
        :total="data?.summary.executions"
        :page="page"
        @page-change="load"
        @retry="load(page)">
        <template #filters>
            <observation-mode
                @refresh="load(page)"
                mode="history"
                @change="switchMode" />
            <form
                class="ont-query"
                @submit.prevent="search">
                <el-input
                    aria-label="搜索执行记录"
                    placeholder="资源名、请求 ID 或错误码"
                    v-model="keyword"
                    maxlength="128"
                    clearable />
                <el-select
                    aria-label="执行类型"
                    placeholder="全部类型"
                    v-model="kind"
                    @change="clearResource">
                    <el-option
                        value=""
                        label="全部类型" />
                    <el-option
                        v-if="can('aip:agent:read')"
                        value="AGENT"
                        label="助手" />
                    <el-option
                        v-if="can('aip:logic:read')"
                        value="AI_LOGIC"
                        label="AIP Logic" />
                </el-select>
                <el-select
                    aria-label="执行状态"
                    placeholder="全部状态"
                    v-model="status"
                    @change="search">
                    <el-option
                        value=""
                        label="全部状态" />
                    <el-option
                        value="SUCCEEDED"
                        label="成功" />
                    <el-option
                        value="FAILED"
                        label="失败" />
                    <el-option
                        value="RUNNING"
                        label="运行中" />
                </el-select>
                <el-select
                    aria-label="时间范围"
                    v-model="days"
                    @change="search">
                    <el-option
                        v-for="n in [1, 7, 14, 30]"
                        :key="n"
                        :value="String(n)"
                        :label="'最近 ' + n + ' 天'" />
                </el-select>
                <el-input
                    aria-label="模型名称"
                    placeholder="模型全名"
                    v-model="model"
                    maxlength="256"
                    clearable />
                <el-button
                    native-type="submit"
                    type="primary">
                    <ont-icon name="lucide:search" />
                    查询
                </el-button>
                <el-button @click="reset">重置</el-button>
                <el-button
                    text
                    :aria-expanded="advanced"
                    @click="advanced = !advanced">
                    更多筛选{{ activeCount ? ' (' + activeCount + ')' : '' }}
                    <ont-icon
                        :name="
                            advanced
                                ? 'lucide:chevron-up'
                                : 'lucide:chevron-down'
                        " />
                </el-button>
                <div
                    v-if="advanced"
                    class="ont-extra">
                    <label>
                        运行版本
                        <el-input-number
                            aria-label="运行版本"
                            v-model="release"
                            :controls="false"
                            :precision="0"
                            :min="0"
                            placeholder="全部，0 为草稿" />
                    </label>
                    <label>
                        耗时区间（ms）
                        <el-input-number
                            aria-label="最小耗时"
                            v-model="minMs"
                            :controls="false"
                            :precision="0"
                            :min="0"
                            placeholder="最小值" />
                    </label>
                    <span>至</span>
                    <el-input-number
                        aria-label="最大耗时"
                        v-model="maxMs"
                        :controls="false"
                        :precision="0"
                        :min="0"
                        placeholder="最大值" />
                    <span
                        v-if="invalidRange"
                        role="alert">
                        最大耗时不能小于最小耗时
                    </span>
                </div>
            </form>
        </template>

        <div class="ont-overview">
            <el-tag
                v-if="resourceId"
                closable
                @close="clearResource">
                资源 · {{ data?.items[0]?.name || resourceId }}
            </el-tag>
            <usage-trend
                v-if="data"
                :data="data"
                :days="Number(applied.days)" />
            <div class="ont-history">
                <strong>执行历史</strong>
                <small>点击资源查看 Trace · 耗时包含子调用</small>
            </div>
        </div>
        <ont-data-table
            :data="data?.items ?? []"
            size="small"
            empty-text="没有匹配的执行记录"
            @row-dblclick="inspect">
            <column
                label="开始时间"
                width="144">
                <template #default="{ row }">
                    {{
                        new Date(row.startedAt).toLocaleString('zh-CN', {
                            hour12: false,
                        })
                    }}
                </template>
            </column>
            <column
                label="资源"
                min-width="138"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="inspect(row)">
                        {{ row.name }}
                    </el-button>
                </template>
            </column>
            <column
                label="类型"
                width="84">
                <template #default="{ row }">
                    {{ row.kind === 'AI_LOGIC' ? 'AIP Logic' : '助手' }}
                </template>
            </column>
            <column
                label="版本"
                width="56">
                <template #default="{ row }">
                    {{ row.release ? 'V' + row.release : '草稿' }}
                </template>
            </column>
            <column
                label="状态"
                width="72">
                <template #default="{ row }">
                    <el-tag
                        size="small"
                        :type="
                            row.status === 'FAILED'
                                ? 'danger'
                                : row.status === 'SUCCEEDED'
                                  ? 'success'
                                  : 'info'
                        ">
                        {{
                            row.status === 'FAILED'
                                ? '失败'
                                : row.status === 'SUCCEEDED'
                                  ? '成功'
                                  : '运行中'
                        }}
                    </el-tag>
                </template>
            </column>
            <column
                label="耗时"
                width="84"
                align="right">
                <template #default="{ row }">{{ row.elapsedMs }} ms</template>
            </column>
            <column
                label="模型请求"
                prop="calls"
                width="76"
                align="right" />
            <column
                label="Token"
                width="92"
                align="right">
                <template #default="{ row }">{{ tokens(row) }}</template>
            </column>
            <column
                label="错误码"
                prop="errorCode"
                min-width="132"
                show-overflow-tooltip />
            <column
                label="请求 ID"
                prop="requestId"
                min-width="112"
                show-overflow-tooltip />
            <column
                label="操作"
                fixed="right"
                width="154">
                <template #default="{ row }">
                    <div class="ont-links">
                        <el-button
                            type="primary"
                            link
                            @click="inspect(row)">
                            Trace
                        </el-button>
                        <el-button
                            type="primary"
                            link
                            @click="lookup = row">
                            全链路
                        </el-button>
                        <el-button
                            v-if="can('lineage:graph:read')"
                            type="primary"
                            link
                            @click="emit('lineage', row.kind, row.resourceId)">
                            血缘
                        </el-button>
                    </div>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <execution-dialog
                v-if="lookup"
                :target="lookup"
                @close="lookup = undefined"
                @lineage="(kind, id) => emit('lineage', kind, id)" />
            <trace-dialog
                v-if="detail"
                :agent-id="detail.resourceId"
                :logic="detail.kind === 'AI_LOGIC'"
                :request-id="detail.requestId"
                @close="detail = undefined" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElTableColumn,
    ElInput,
    ElInputNumber,
    ElButton,
    ElOption,
    ElSelect,
    ElTag,
} from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import TraceDialog from '../studio/trace-dialog.vue'
import {
    executions,
    tokens,
    type Run,
    type Observation,
    type Scope,
} from './api'
import UsageTrend from './usage-trend.vue'
import ExecutionList from './execution-list.vue'
import type { ObservationModeKey } from './execution'
import ExecutionDialog from './execution-dialog.vue'
import ObservationMode from './observation-mode.vue'
defineOptions({ name: 'AipObservability' })
const { initial } = defineProps<{ initial?: Scope & { traceId?: string } }>()
const emit = defineEmits<{ lineage: [kind: string, id: string] }>()
const { can } = usePermissions()
const initialTrace = ref(initial?.traceId)
const mode = ref<ObservationModeKey>(initialTrace.value ? 'chains' : 'history')
const lookup = shallowRef<Run>()
const Column = ElTableColumn<Run>
const advanced = ref(false),
    release = ref<number>(),
    minMs = ref<number>(),
    maxMs = ref<number>()
const invalidRange = computed(
    () =>
        minMs.value != null && maxMs.value != null && minMs.value > maxMs.value
)
const activeCount = computed(
    () =>
        [
            applied.value.release,
            applied.value.minMs,
            applied.value.maxMs,
        ].filter(Boolean).length
)
const kind = ref(initial?.kind ?? ''),
    resourceId = ref(initial?.resourceId ?? ''),
    model = ref(initial?.model ?? ''),
    days = ref('7'),
    status = ref(''),
    keyword = ref('')
const loading = ref(false),
    error = ref(''),
    page = ref(1)
const data = shallowRef<Observation>(),
    detail = shallowRef<Run>()
let active: AbortController | undefined
function filters() {
    return {
        kind: kind.value,
        release: release.value?.toString(),
        minMs: minMs.value?.toString(),
        maxMs: maxMs.value?.toString(),
        model: model.value.trim(),
        days: days.value,
        resourceId: resourceId.value,
        status: status.value,
        keyword: keyword.value.trim(),
    }
}
const applied = shallowRef(filters())
function inspect(row: Run) {
    detail.value = row
}
function clearResource() {
    resourceId.value = ''
    search()
}
function reset() {
    keyword.value =
        kind.value =
        status.value =
        resourceId.value =
        model.value =
            ''
    days.value = '7'
    minMs.value = maxMs.value = release.value = undefined
    search()
}
function search() {
    if (invalidRange.value) {
        advanced.value = true
        return
    }
    applied.value = filters()
    void load(1)
}
async function load(next: number) {
    active?.abort()
    const { signal } = (active = new AbortController())
    page.value = next
    loading.value = true
    error.value = ''
    try {
        const result = await executions(applied.value, next, signal)
        if (signal.aborted) return
        if (!result.items.length && next > 1)
            return void load(
                Math.max(1, Math.ceil(result.summary.executions / 20))
            )
        data.value = result
    } catch (e) {
        if (!signal.aborted) {
            data.value = undefined
            error.value = failureMessage(e)
        }
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => active?.abort())
function switchMode(next: ObservationModeKey) {
    initialTrace.value = undefined
    mode.value = next
    if (next !== 'history') return
    if (!data.value && !loading.value) void load(page.value)
}
if (mode.value === 'history') void load(1)
</script>
<style scoped>
.ont-links {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-links button {
    margin: 0;
}
.ont-overview {
    padding: 0 20px;
}
.ont-extra {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
    width: 100%;
    font-size: 13px;
}
.ont-extra label {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-extra .el-input-number {
    width: 140px;
}
.ont-extra [role='alert'] {
    color: var(--el-color-danger);
}

.ont-query,
.ont-history {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
}
.ont-query {
    width: 100%;
}
.ont-query .el-input {
    flex: 1 1 150px;
    min-width: 128px;
}
.ont-query .el-input:first-child {
    flex-basis: 220px;
}
.ont-query .el-select {
    width: 128px;
}
.ont-query .el-button + .el-button {
    margin-left: 0;
}
.ont-history {
    padding: 8px 0 12px;
}
.ont-history small {
    color: var(--el-text-color-secondary);
}
</style>
