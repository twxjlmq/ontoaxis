<template>
    <div class="tools">
        <el-segmented
            v-model="panel"
            aria-label="结果视图"
            :options="['测试用例', '指标面板']" />
        <el-select
            v-model="runId"
            aria-label="选择运行"
            :loading="loading"
            placeholder="选择历史运行"
            @change="reset">
            <el-option
                v-for="r in history"
                :key="r.id"
                :value="r.id"
                :label="
                    formatRecordTime(r.startedAt) +
                    ' · V' +
                    r.version +
                    ' · ' +
                    r.id.slice(0, 8)
                " />
        </el-select>
        <el-button
            :loading="loading"
            @click="load(1)">
            刷新
        </el-button>
        <el-button
            v-if="history.length < total"
            :disabled="loading"
            @click="load(page + 1)">
            加载更多
        </el-button>
        <el-checkbox
            v-if="panel === '测试用例'"
            v-model="failed">
            仅看未通过和错误
        </el-checkbox>
        <el-tag
            v-if="metric && panel === '测试用例'"
            closable
            @close="metric = ''">
            指标 · {{ metric }}
        </el-tag>
    </div>
    <el-alert
        v-if="error"
        type="error"
        :title="error"
        :closable="false" />
    <template v-if="current">
        <suite-metrics
            v-if="panel === '指标面板'"
            :current="current"
            :history="history"
            @inspect="drill" />
        <template v-else>
            <div class="summary">
                <button
                    v-for="card in cards"
                    :key="card.name"
                    type="button"
                    :aria-pressed="target === card.name"
                    @click="toggleTarget(card.name)">
                    <strong>{{ card.name }} · V{{ card.release }}</strong>
                    <b>{{ card.rate }}%</b>
                    <span>
                        通过 {{ card.passed }} / {{ card.count }} 条用例 · 平均
                        {{ card.mean }} ms
                    </span>
                </button>
            </div>
            <small>
                每个用例的全部指标和迭代通过才计入通过数。点击目标卡片筛选，再次点击取消。
            </small>
            <ont-data-table
                :data="filtered"
                size="small"
                empty-text="没有匹配的执行记录"
                @row-dblclick="inspect">
                <column
                    label="测试用例"
                    min-width="160"
                    fixed>
                    <template #default="{ row }">
                        {{ caseLabel(row) }} · 第 {{ row.iteration }} 次
                    </template>
                </column>
                <column
                    label="目标"
                    prop="target.name"
                    min-width="140" />
                <column
                    label="联合判定"
                    width="108">
                    <template #default="{ row }">
                        <el-tag :type="tone(row.status)">
                            {{ label(row.status) }}
                        </el-tag>
                    </template>
                </column>
                <column
                    v-for="name in metrics"
                    :key="name"
                    :label="name"
                    min-width="130">
                    <template #default="{ row }">
                        <el-tag
                            v-for="m in row.metrics.filter(
                                (m) => m.name === name
                            )"
                            :key="m.name"
                            :type="tone(m.status)"
                            effect="plain">
                            {{ label(m.status)
                            }}{{ m.score != null ? ' · ' + m.score : '' }}
                        </el-tag>
                        <span v-if="!row.metrics.some((m) => m.name === name)">
                            —
                        </span>
                    </template>
                </column>
                <column
                    label="耗时"
                    width="108">
                    <template #default="{ row }">
                        {{ row.elapsedMs }} ms
                    </template>
                </column>
                <column
                    label="模型调用"
                    prop="modelCalls"
                    width="80" />
                <column
                    label="操作"
                    width="76"
                    fixed="right">
                    <template #default="{ row }">
                        <el-button
                            type="primary"
                            link
                            @click="inspect(row)">
                            调试
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
        </template>
        <ont-management-dialog
            v-if="detail"
            title="调试测试用例"
            :description="
                detail.target.name +
                ' · V' +
                detail.target.release +
                ' · ' +
                caseLabel(detail) +
                ' · 第 ' +
                detail.iteration +
                ' 次'
            "
            width="min(1220px,97vw)"
            @close="detail = undefined">
            <el-segmented
                v-model="section"
                :options="sections(detail)" />
            <el-alert
                v-if="detail.errorCode"
                :title="detail.errorCode"
                type="error"
                :closable="false" />
            <agent-trace
                v-if="
                    section === '准备函数' &&
                    detail.preparationId &&
                    detail.preparationRequestId
                "
                :agent-id="detail.preparationId"
                logic
                :request-id="detail.preparationRequestId" />
            <agent-trace
                v-if="detail.requestId"
                v-show="section === '执行链路'"
                :agent-id="detail.target.resourceId"
                :logic="detail.target.kind === 'LOGIC'"
                :request-id="detail.requestId" />
            <template v-if="section === '评估器'">
                <p v-if="!detail.metrics.length">目标未完成，暂无判定结果。</p>
                <section
                    v-for="m in detail.metrics"
                    :key="m.name">
                    <strong>{{ m.name }}</strong>
                    <el-tag :type="tone(m.status)">
                        {{ label(m.status) }}
                    </el-tag>
                    <span v-if="m.score != null">实测 {{ m.score }}</span>
                    <p v-if="m.errorCode">{{ m.errorCode }}</p>
                    <p v-if="m.graderSpan">
                        {{ m.graderSpan.name }} ·
                        {{ m.graderSpan.elapsedMs }} ms · 输入 Token
                        {{ m.graderSpan.inputTokens ?? '未报告' }} · 输出 Token
                        {{ m.graderSpan.outputTokens ?? '未报告' }}
                    </p>
                </section>
            </template>
            <template v-if="section === '隔离场景'">
                <p v-if="!detail.changes.length">没有可展示的模拟变更。</p>
                <ol v-else>
                    <li
                        v-for="(change, i) in detail.changes"
                        :key="i + '-' + change.object">
                        {{ change.operation }} · {{ change.object }}
                        {{ change.properties.join('、') }}
                    </li>
                </ol>
            </template>
            <template #footer>
                <el-button @click="detail = undefined">返回运行结果</el-button>
            </template>
        </ont-management-dialog>
    </template>
    <p v-else-if="!loading && !error">暂无运行结果。</p>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElOption,
    ElSelect,
    ElSegmented,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntDataTable,
    OntManagementDialog,
    formatRecordTime,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import AgentTrace from '../studio/agent-trace.vue'
import SuiteMetrics from './suite-metrics.vue'
import { outcomes } from '../studio/eval-api'
import { listRuns, type Draft, type Execution, type Result } from './api'
const { saved, latest, initialRun } = defineProps<{
    saved: Draft
    latest?: Execution
    initialRun?: string
}>()
const Column = ElTableColumn<Result>
const history = shallowRef<Execution[]>(latest ? [latest] : []),
    runId = ref(latest?.id ?? ''),
    detail = shallowRef<Result>()
const current = computed(() => history.value.find((r) => r.id === runId.value))
const error = ref(''),
    loading = ref(false),
    page = ref(1),
    total = ref(0)
const target = ref(''),
    panel = ref('测试用例'),
    metric = ref(''),
    failed = ref(false),
    section = ref('执行链路')
const rows = computed(() => current.value?.results ?? [])
const filtered = computed(() =>
    rows.value.filter(
        (row) =>
            (!target.value || row.target.name === target.value) &&
            (!metric.value ||
                row.metrics.some(
                    (m) =>
                        m.name === metric.value &&
                        (!failed.value || m.status !== 'PASSED')
                )) &&
            (!failed.value || row.status !== 'PASSED')
    )
)
const metrics = computed(() =>
    Array.from(new Set(rows.value.flatMap((r) => r.metrics.map((m) => m.name))))
)
const cards = computed(() =>
    Array.from(new Set(rows.value.map((r) => r.target.name))).map((name) => {
        const results = rows.value.filter((r) => r.target.name === name)
        const count = new Set(results.map((r) => r.caseNumber)).size
        const passed =
            count -
            new Set(
                results
                    .filter((r) => r.status !== 'PASSED')
                    .map((r) => r.caseNumber)
            ).size
        return {
            name,
            count,
            passed,
            release: results[0].target.release,
            rate: Math.round((passed * 100) / count),
            mean: Math.round(
                results.reduce((s, r) => s + r.elapsedMs, 0) / results.length
            ),
        }
    })
)
function toggleTarget(name: string) {
    target.value = target.value === name ? '' : name
    metric.value = ''
}
function reset() {
    target.value = ''
    metric.value = ''
    detail.value = undefined
    failed.value = false
}
function drill(id: string, name: string, field: string, failures: boolean) {
    runId.value = id
    target.value = name
    metric.value = field
    failed.value = failures
    panel.value = '测试用例'
}
function sections(row: Result) {
    return [
        ...(row.requestId ? ['执行链路'] : []),
        ...(row.preparationId && row.preparationRequestId ? ['准备函数'] : []),
        '评估器',
        '隔离场景',
    ]
}
function inspect(row: Result) {
    section.value = sections(row)[0]
    detail.value = row
}
function caseLabel(row: Result) {
    const fallback = '用例 ' + row.caseNumber
    return saved.version === current.value?.version
        ? (saved.definition.cases[row.caseNumber - 1]?.name ?? fallback)
        : fallback
}
function tone(status: string) {
    return status === 'PASSED'
        ? 'success'
        : status === 'FAILED'
          ? 'warning'
          : 'danger'
}
function label(status: string) {
    return outcomes[status as keyof typeof outcomes]
}
const controller = new AbortController()
onScopeDispose(() => controller.abort())
async function load(next: number) {
    if (loading.value) return
    loading.value = true
    error.value = ''
    try {
        const data = await listRuns(saved.id, next, controller.signal)
        if (controller.signal.aborted) return
        const selected = next === 1 && !latest && initialRun ? initialRun : ''
        const pinned =
            selected && !data.items.some((r) => r.id === selected)
                ? (await listRuns(saved.id, 1, controller.signal, selected))
                      .items
                : []
        if (controller.signal.aborted) return
        const runs =
            next === 1 && latest
                ? [latest, ...data.items]
                : next === 1
                  ? [...pinned, ...data.items]
                  : [...history.value, ...data.items]
        history.value = Array.from(new Map(runs.map((r) => [r.id, r])).values())
        if (!current.value || next === 1) {
            runId.value = selected || (runs[0]?.id ?? '')
            if (selected && !runs.some((r) => r.id === selected))
                error.value = '指定运行已不可见，请选择其他记录。'
            reset()
        }
        total.value = data.total
        page.value = next
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
void load(1)
</script>
<style scoped>
.tools {
    display: flex;
    gap: 12px;
    align-items: center;
    flex-wrap: wrap;
}
.tools .el-select {
    width: min(360px, 100%);
}
.summary {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(200px, 100%), 1fr));
    gap: 12px;
}
.summary button {
    cursor: pointer;
    text-align: left;
    padding: 14px 18px;
    display: grid;
    gap: 8px;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: 8px;
    color: var(--el-text-color-primary);
    overflow-wrap: anywhere;
}
.summary button:hover,
.summary button[aria-pressed='true'] {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
b {
    font-size: 24px;
    color: var(--el-color-primary);
}
span,
small {
    color: var(--el-text-color-secondary);
}
section,
li {
    padding: 14px 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
</style>
