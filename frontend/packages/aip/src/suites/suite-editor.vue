<template>
    <section class="workspace">
        <header>
            <el-button
                text
                aria-label="返回评估集列表"
                :disabled="busy"
                @click="back">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <el-input
                v-model="draft.name"
                aria-label="评估集名称"
                placeholder="输入评估集名称"
                maxlength="100"
                :disabled="!editable || busy" />
            <el-tag v-if="saved.id">V{{ saved.version }}</el-tag>
            <small v-if="dirty">未保存</small>
            <span class="gap" />
            <el-button
                v-if="saved.id && editable"
                :disabled="busy"
                type="danger"
                text
                @click="deleting = true">
                删除评估集
            </el-button>
            <el-button
                v-if="editable"
                :disabled="busy || !!issue || !dirty"
                @click="save">
                保存
            </el-button>
            <el-button
                v-if="runnable"
                type="primary"
                :loading="busy"
                :disabled="!!issue"
                @click="start(0)">
                {{ dirty ? '保存并运行' : '运行评估集' }}
            </el-button>
        </header>
        <el-tabs v-model="tab">
            <el-tab-pane
                label="测试用例"
                name="tests" />
            <el-tab-pane
                label="运行结果"
                name="results"
                :disabled="!saved.id || busy" />
        </el-tabs>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <suite-results
            :key="latest?.id"
            v-if="tab === 'results'"
            :saved="saved"
            :latest="latest"
            :initial-run="initialRun" />
        <template v-else>
            <div class="config">
                <section>
                    <div class="bar">
                        <strong>目标函数 · {{ draft.targets.length }}/4</strong>
                        <el-button
                            v-if="editable"
                            link
                            type="primary"
                            :disabled="busy || draft.targets.length >= 4"
                            @click="targetIndex = draft.targets.length">
                            ＋ 添加目标函数
                        </el-button>
                    </div>
                    <div
                        v-for="(target, i) in draft.targets"
                        :key="target.name"
                        class="rule">
                        <ont-icon
                            :name="
                                target.kind === 'LOGIC'
                                    ? 'lucide:workflow'
                                    : 'lucide:bot'
                            " />
                        <el-button
                            link
                            type="primary"
                            :disabled="busy || !editable"
                            @click="targetIndex = i">
                            {{ target.name }}
                        </el-button>
                        <small>
                            {{ target.kind === 'LOGIC' ? 'AIP Logic' : '助手' }}
                            · V{{ target.release }}
                        </small>
                        <span class="gap" />
                        <small>
                            {{
                                Object.entries(target.bindings)
                                    .map(([k, v]) => k + ' ← ' + v)
                                    .join('，') || '无输入'
                            }}
                        </small>
                        <el-button
                            v-if="editable"
                            text
                            size="small"
                            :disabled="busy"
                            :aria-label="'移除目标 ' + target.name"
                            @click="removeTarget(i)">
                            <ont-icon name="lucide:x" />
                        </el-button>
                    </div>
                    <p v-if="!draft.targets.length">
                        添加已发布的函数或助手，将其输入映射到下方的用例列。
                    </p>
                </section>
                <section>
                    <div class="bar">
                        <strong>评估器 · {{ draft.metrics.length }}/8</strong>
                        <el-button
                            v-if="editable"
                            link
                            type="primary"
                            :disabled="
                                busy ||
                                !draft.targets.length ||
                                draft.metrics.length >= 8
                            "
                            @click="metricIndex = draft.metrics.length">
                            ＋ 添加评估器
                        </el-button>
                    </div>
                    <div
                        v-for="(metric, i) in draft.metrics"
                        :key="metric.name"
                        class="rule">
                        <ont-icon name="lucide:flask-conical" />
                        <el-button
                            link
                            type="primary"
                            :disabled="busy || !editable"
                            @click="metricIndex = i">
                            {{ metric.name }}
                        </el-button>
                        <small>
                            {{
                                metric.targets?.length
                                    ? metric.targets
                                          .map(
                                              (n) => draft.targets[n - 1]?.name
                                          )
                                          .join('、')
                                    : '全部目标'
                            }}
                            · {{ metric.block || '最终输出' }}
                        </small>
                        <span class="gap" />
                        <small>
                            {{ modeLabel(metric)
                            }}{{
                                metric.expectedColumn
                                    ? ' · ' + metric.expectedColumn
                                    : ''
                            }}
                        </small>
                        <el-button
                            v-if="editable"
                            text
                            size="small"
                            :aria-label="'移除指标 ' + metric.name"
                            :disabled="busy"
                            @click="draft.metrics.splice(i, 1)">
                            <ont-icon name="lucide:x" />
                        </el-button>
                    </div>
                    <p v-if="!draft.metrics.length">
                        将实测值与预期列对照。所有适用指标和全部迭代均通过，用例才算通过。
                    </p>
                </section>
            </div>
            <div class="bar">
                <strong>测试用例 · {{ draft.cases.length }}/8</strong>
                <span class="gap" />
                <el-button
                    v-if="canSuggest"
                    :disabled="
                        busy ||
                        !columns.length ||
                        (draft.cases.length >= 8 && draft.metrics.length >= 8)
                    "
                    @click="suggesting = true">
                    <template #icon>
                        <ont-icon name="lucide:sparkles" />
                    </template>
                    AI 生成
                </el-button>
                <el-button
                    v-if="editable"
                    :disabled="busy"
                    @click="editingColumns = true">
                    编辑用例参数
                </el-button>
            </div>
            <ont-data-table
                :data="draft.cases"
                size="small">
                <column
                    label="用例名称"
                    fixed
                    min-width="158">
                    <template #default="{ row }">
                        <el-input
                            v-model="row.name"
                            aria-label="用例名称"
                            placeholder="输入名称"
                            maxlength="64"
                            :disabled="!editable || busy" />
                    </template>
                </column>
                <column
                    v-for="c in columns"
                    :key="c"
                    :label="c"
                    min-width="200">
                    <template #default="{ row }">
                        <el-tag v-if="row.scenario?.inputs[c]">
                            {{ row.scenario.inputs[c] }}
                        </el-tag>
                        <el-input
                            v-else
                            v-model="row.values[c]"
                            :aria-label="row.name + ' · ' + c"
                            type="textarea"
                            :autosize="{ minRows: 1, maxRows: 5 }"
                            maxlength="2000"
                            placeholder="输入文本"
                            :disabled="!editable || busy" />
                    </template>
                </column>
                <column
                    label="隔离场景"
                    width="112">
                    <template #default="{ row, $index }">
                        <el-button
                            link
                            type="primary"
                            :disabled="busy || (!editable && !row.scenario)"
                            @click="scenarioIndex = $index">
                            {{ scenarioTitle(row.scenario) }}
                        </el-button>
                    </template>
                </column>
                <column
                    label="操作"
                    fixed="right"
                    width="110">
                    <template #default="{ $index }">
                        <el-button
                            v-if="runnable"
                            link
                            type="primary"
                            :disabled="busy || !!issue"
                            @click="start($index + 1)">
                            单例
                        </el-button>
                        <el-button
                            v-if="editable"
                            link
                            type="danger"
                            :disabled="busy || draft.cases.length === 1"
                            @click="draft.cases.splice($index, 1)">
                            删除
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
            <div class="bar">
                <el-button
                    v-if="editable"
                    link
                    type="primary"
                    :disabled="busy || draft.cases.length >= 8"
                    @click="addCase">
                    ＋ 添加测试用例
                </el-button>
                <small v-if="issue">{{ issue }}</small>
            </div>
        </template>
        <suggestion-dialog
            v-if="suggesting && canSuggest"
            :definition="draft"
            :columns="columns"
            :replace-placeholder="replacePlaceholder"
            @close="suggesting = false"
            @apply="applySuggestions" />
        <column-dialog
            v-if="editingColumns"
            :columns="columns"
            :definition="draft"
            @close="editingColumns = false"
            @apply="
                (v) => {
                    draft = v
                    editingColumns = false
                }
            " />
        <target-dialog
            v-if="targetIndex != null"
            :columns="columns"
            :item="draft.targets[targetIndex]"
            @close="targetIndex = undefined"
            @apply="setTarget" />
        <metric-dialog
            v-if="metricIndex != null"
            :item="draft.metrics[metricIndex]"
            :targets="draft.targets"
            :columns="columns"
            @close="metricIndex = undefined"
            @apply="setMetric" />
        <scenario-dialog
            v-if="scenarioIndex != null"
            :item="draft.cases[scenarioIndex]"
            :targets="draft.targets"
            :columns="columns"
            :editable="editable"
            @apply="setScenario"
            @close="scenarioIndex = undefined" />
        <run-dialog
            v-if="caseNumber != null"
            :definition="saved.definition"
            :case-number="caseNumber"
            :version="saved.version"
            :allowed="allowed"
            :busy="busy"
            @run="execute"
            @close="caseNumber = undefined" />
        <ont-confirm-dialog
            v-if="discard"
            title="离开评估集"
            confirm-icon="lucide:trash-2"
            message="放弃未保存的修改？"
            confirm-text="放弃更改"
            @close="resolve(false)"
            @confirm="resolve(true)" />
        <ont-management-dialog
            v-if="deleting"
            title="删除评估集"
            :busy="busy"
            @close="deleting = false">
            <p>确定删除「{{ saved.definition.name }}」和全部运行记录吗？</p>
            <template #footer>
                <el-button
                    :disabled="busy"
                    @click="deleting = false">
                    取消
                </el-button>
                <el-button
                    type="danger"
                    :loading="busy"
                    @click="remove">
                    删除
                </el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { ref, computed, shallowRef, toRaw } from 'vue'
import {
    ElButton,
    ElAlert,
    ElTabs,
    ElTabPane,
    ElInput,
    ElTag,
    ElTableColumn,
    ElMessage,
} from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    OntDataTable,
    OntIcon,
    usePermissions,
    useUnsavedChanges,
} from '@ontoaxis/ui'
import { HttpError, failureMessage } from '@ontoaxis/web'
import {
    deleteSuite,
    saveSuite,
    runSuite,
    type Draft,
    type Target,
    type TestCase,
    type Metric,
    type Scenario,
    type Execution,
    type Request,
} from './api'
import { matchModes } from '../studio/eval-api'
import { evaluatorIssue } from '../studio/eval-case'
import TargetDialog from './target-dialog.vue'
import MetricDialog from './metric-dialog.vue'
import ColumnDialog from './column-dialog.vue'
import SuggestionDialog from './suggestion-dialog.vue'
import ScenarioDialog from './scenario-dialog.vue'
import RunDialog from './run-dialog.vue'
import SuiteResults from './suite-results.vue'
const { suite, registerLeaveGuard, initialRun } = defineProps<{
    suite: Draft
    initialRun?: string
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{ close: [] }>()
const Column = ElTableColumn<TestCase>
const saved = shallowRef(suite),
    draft = ref(structuredClone(toRaw(suite.definition)))
const latest = shallowRef<Execution>()
const tab = ref(initialRun ? 'results' : 'tests'),
    error = ref(''),
    busy = ref(false),
    deleting = ref(false)
const targetIndex = ref<number>(),
    metricIndex = ref<number>(),
    scenarioIndex = ref<number>(),
    editingColumns = ref(false),
    caseNumber = ref<number>()
const dirty = computed(
    () => JSON.stringify(draft.value) !== JSON.stringify(saved.value.definition)
)
const { discard, resolve, canLeave } = useUnsavedChanges(
    dirty,
    busy,
    registerLeaveGuard
)
const { canOperate, can } = usePermissions()
const suggesting = ref(false)
const route = (t: Target) => (t.kind === 'LOGIC' ? '/aip/logic' : '/aip/evals')
const editable = computed(() =>
    saved.value.definition.targets.every((t) => canOperate(route(t), 'update'))
)
const canSuggest = computed(
    () =>
        editable.value &&
        can('system:llm-provider:execute') &&
        (canOperate('/aip/evals', 'update') ||
            canOperate('/aip/logic', 'update'))
)
const replacePlaceholder = computed(() => {
    const [first] = draft.value.cases
    return (
        !saved.value.id &&
        draft.value.cases.length === 1 &&
        first.name === '用例 1' &&
        !first.scenario &&
        Object.values(first.values).every((v) => v === '')
    )
})
function applySuggestions(cases: TestCase[], metrics: Metric[]) {
    if (busy.value || !canSuggest.value) return
    if (replacePlaceholder.value && cases.length) draft.value.cases = []
    draft.value.cases.push(...cases)
    draft.value.metrics.push(...metrics)
    suggesting.value = false
}
const allowed = computed(() =>
    draft.value.targets
        .map((t, i) =>
            canOperate(route(t), 'execute') &&
            (t.kind === 'LOGIC' || can('system:llm-provider:execute'))
                ? i + 1
                : 0
        )
        .filter(Boolean)
)
const runnable = computed(() => allowed.value.length > 0)
const columns = computed(() =>
    draft.value.columns?.length
        ? draft.value.columns
        : Array.from(
              new Set(
                  draft.value.cases.flatMap((c) => [
                      ...Object.keys(c.values),
                      ...Object.keys(c.scenario?.inputs ?? {}),
                  ])
              )
          )
)
function scenarioTitle(s?: Scenario) {
    if (!s) return '配置场景'
    const edits = s.expected.length + ' 项变更'
    if (!s.preparation) return edits
    return s.expected.length ? '准备 + ' + edits : '已配置准备'
}
function modeLabel(m: Metric) {
    return (
        matchModes[m.matchMode as keyof typeof matchModes] +
        (m.threshold != null
            ? ' · ' + m.threshold
            : m.goal === false
              ? ' · 假'
              : '')
    )
}
const issue = computed(() => {
    const d = draft.value
    if (!d.name.trim()) return '请填写评估集名称。'
    if (!d.targets.length) return '请添加目标函数。'
    if (
        d.cases.some((c) => !c.name.trim()) ||
        new Set(d.cases.map((c) => c.name.trim())).size !== d.cases.length
    )
        return '用例名称不能为空或重复。'
    for (const c of d.cases) {
        if (c.scenario?.mode === 'ONTOLOGY') {
            const { preparation, expected } = c.scenario
            if (preparation && !can('aip:logic:read'))
                return '保存准备函数需要 AIP Logic 查看权限。'
            if (
                preparation &&
                Object.values(preparation.bindings).some(
                    (col) => !columns.value.includes(col)
                )
            )
                return c.name + ' · 请检查准备函数参数映射。'
            if (!preparation && !expected.length)
                return c.name + ' · 请添加准备函数或预期变更。'
            if (expected.length && d.targets.some((t) => t.kind !== 'LOGIC'))
                return (
                    c.name +
                    ' · 仅当全部目标为 AIP Logic 时才能断言目标的预期变更。'
                )
        }
        if (
            d.targets.some(
                (t) =>
                    t.kind === 'AGENT' &&
                    !c.scenario?.inputs[t.bindings.question] &&
                    !c.values[t.bindings.question]?.trim()
            )
        )
            return c.name + ' · 请填写映射到助手问题的输入列。'
        if (
            !c.scenario?.expected.length &&
            d.targets.some(
                (_, i) =>
                    !d.metrics.some(
                        (m) => !m.targets?.length || m.targets.includes(i + 1)
                    )
            )
        )
            return '没有预期变更时，请为每个目标添加适用的评估器。'
        for (const m of d.metrics) {
            const message = evaluatorIssue({
                ...m,
                inputs: {},
                expected: c.scenario?.inputs[m.expectedColumn]
                    ? '映射值'
                    : (c.values[m.expectedColumn] ?? ''),
            })
            if (message) return c.name + ' · ' + m.name + ' · ' + message
        }
    }
    return ''
})
function addCase() {
    let i = draft.value.cases.length + 1
    while (draft.value.cases.some((c) => c.name === '用例 ' + i)) i++
    draft.value.cases.push({
        name: '用例 ' + i,
        values: Object.fromEntries(columns.value.map((c) => [c, ''])),
    })
}
function setTarget(t: Target) {
    const index = targetIndex.value
    if (index == null) return
    if (
        draft.value.targets.some(
            (row, i) => i !== index && row.name === t.name.trim()
        )
    )
        return ElMessage.warning('目标名称已存在。')
    draft.value.targets[index] = { ...t, name: t.name.trim() }
    targetIndex.value = undefined
}
function removeTarget(index: number) {
    const d = draft.value
    if (
        d.metrics.some(
            (m) => m.targets?.length === 1 && m.targets[0] === index + 1
        )
    )
        return ElMessage.warning('请先调整只适用于此目标的评估器。')
    d.targets.splice(index, 1)
    for (const m of d.metrics)
        m.targets = m.targets
            ?.filter((t) => t !== index + 1)
            .map((t) => (t > index + 1 ? t - 1 : t))
}
function setMetric(m: Metric) {
    const i = metricIndex.value
    if (i == null) return
    if (
        draft.value.metrics.some(
            (row, index) => i !== index && row.name === m.name
        )
    )
        return ElMessage.warning('指标名称已存在。')
    draft.value.metrics[i] = m
    metricIndex.value = undefined
}
function setScenario(s?: Scenario) {
    if (scenarioIndex.value != null) {
        const c = draft.value.cases[scenarioIndex.value]
        for (const col of Object.keys(s?.inputs ?? {})) c.values[col] = ''
        c.scenario = s
    }
    scenarioIndex.value = undefined
}
async function back() {
    if (await canLeave()) emit('close')
}
async function save() {
    if (busy.value || !editable.value || issue.value) return false
    busy.value = true
    error.value = ''
    try {
        const next = await saveSuite(saved.value.id, {
            version: saved.value.version,
            definition: {
                ...draft.value,
                name: draft.value.name.trim(),
                cases: draft.value.cases.map((c) => ({
                    ...c,
                    name: c.name.trim(),
                })),
                columns: columns.value,
            },
        })
        saved.value = next
        draft.value = structuredClone(next.definition)
        latest.value = undefined
        return true
    } catch (e) {
        error.value = failureMessage(e)
        return false
    } finally {
        busy.value = false
    }
}
async function start(number: number) {
    if (busy.value || issue.value || (dirty.value && !(await save()))) return
    caseNumber.value = number
}
async function execute(request: Request) {
    if (busy.value) return
    busy.value = true
    error.value = ''
    try {
        latest.value = await runSuite(saved.value.id, request)
        tab.value = 'results'
    } catch (e) {
        error.value =
            !(e instanceof HttpError) || e.status === 408 || e.status >= 500
                ? '未能确认评估结果，重复运行会再次发送数据，请先刷新运行历史。'
                : failureMessage(e)
    } finally {
        busy.value = false
        caseNumber.value = undefined
    }
}
async function remove() {
    if (busy.value) return
    busy.value = true
    try {
        await deleteSuite(saved.value.id, saved.value.version)
        emit('close')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
        deleting.value = false
    }
}
</script>
<style scoped>
.workspace {
    display: flex;
    flex-direction: column;
    gap: 14px;
    min-width: 0;
    height: 100%;
    overflow: auto;
    padding: 16px;
    background: var(--el-bg-color);
}
header,
.bar,
.rule {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
}
header .el-input {
    max-width: 340px;
    flex: 1;
    min-width: 160px;
}
.gap {
    flex: 1;
}
.bar {
    justify-content: space-between;
    min-height: 32px;
}
.config {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(380px, 100%), 1fr));
    gap: 16px;
}
.config section {
    border: 1px solid var(--el-border-color);
    border-radius: 8px;
    padding: 12px 16px;
    min-width: 0;
}
.rule {
    padding: 8px 0;
    border-top: 1px solid var(--el-border-color-lighter);
    overflow-wrap: anywhere;
}
small,
p {
    color: var(--el-text-color-secondary);
    font-size: 13px;
    line-height: 1.6;
}
.workspace > * {
    flex-shrink: 0;
}
.rule .el-button {
    max-width: 100%;
    white-space: normal;
    height: auto;
}
</style>
