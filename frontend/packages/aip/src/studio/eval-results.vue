<template>
    <el-empty
        v-if="!current && initialRun"
        :description="
            loading
                ? '正在读取指定运行…'
                : error || '该次运行已不存在或不可访问。'
        ">
        <el-button
            v-if="value.runs.length"
            @click="choose(value.runs[0].id)">
            查看最新运行
        </el-button>
    </el-empty>
    <el-empty
        v-else-if="!current"
        :description="
            logic
                ? '暂无运行。请先运行评估。'
                : '暂无运行。请先启用只读助手函数并运行评估。'
        " />
    <div
        v-else
        class="ont-results">
        <aside>
            <strong>运行历史</strong>
            <small>
                {{ experiment ? '实验内' : '最近' }} {{ runs.length }} 次运行
            </small>
            <el-button
                v-if="experiment"
                link
                type="primary"
                @click="clearExperiment">
                清除实验筛选
            </el-button>
            <el-button
                v-else-if="current.experimentId"
                link
                type="primary"
                @click="isolate(current)">
                仅看该实验
            </el-button>
            <nav aria-label="查看运行">
                <button
                    v-for="run in runs"
                    :key="run.id"
                    type="button"
                    :aria-pressed="run.id === first"
                    :title="label(run)"
                    @click="choose(run.id)">
                    <span>
                        {{ target }} V{{ run.release }} · 评估集 V{{
                            run.version
                        }}
                    </span>
                    <small v-if="run.variant">{{ run.variant }}</small>
                    <small>{{ formatRecordTime(run.startedAt) }}</small>
                    <small>
                        {{ recordCreator(run) }} ·
                        {{ run.results.length }} 次执行
                    </small>
                </button>
            </nav>
            <small
                v-if="error"
                role="alert">
                {{ error }}
            </small>
            <el-button
                v-if="hasMore"
                :loading="loading"
                link
                type="primary"
                @click="load()">
                加载更早的运行
            </el-button>
        </aside>
        <div class="ont-analysis">
            <header>
                <strong>
                    {{ target }} V{{ current.release }} · 评估集 V{{
                        current.version
                    }}
                </strong>
                <el-button
                    link
                    type="primary"
                    @click="downloadResults(current)">
                    下载结果
                </el-button>
                <el-select
                    :model-value="logic ? comparisons : comparisons[0]"
                    aria-label="对照运行"
                    :multiple="logic"
                    :multiple-limit="3"
                    collapse-tags
                    collapse-tags-tooltip
                    clearable
                    :placeholder="
                        logic
                            ? '选择同修订的对照运行，最多 3 次'
                            : '对照运行 · 选择同修订记录'
                    "
                    @update:model-value="compare"
                    :disabled="!options.length">
                    <el-option
                        v-for="run in options"
                        :key="run.id"
                        :value="run.id"
                        :label="label(run)" />
                </el-select>
            </header>
            <div class="ont-metrics">
                <section
                    v-for="(run, index) in selected"
                    :key="run.id">
                    <div>
                        <b>{{ caption(index) }} · V{{ run.release }}</b>
                        <small>
                            <template v-if="run.variant">
                                {{ run.variant }} ·
                            </template>
                            {{ recordCreator(run) }} ·
                            {{ formatRecordTime(run.startedAt) }}
                        </small>
                    </div>
                    <dl>
                        <div
                            v-for="(metric, name) in metrics(run)"
                            :key="name">
                            <dt>{{ name }}</dt>
                            <dd>{{ metric }}</dd>
                        </div>
                    </dl>
                    <small>
                        单价 {{ run.pricePerCall }} ·
                        {{ run.results.length }} 次执行
                    </small>
                </section>
            </div>
            <small>
                全部迭代通过才算用例通过。费用按已记录的模型调用估算。对照按用例和迭代次序对应。
                <template v-if="panel === '测试用例' && comparisonOnly">
                    仅在对照中执行的
                    {{ comparisonOnly }} 条结果未列出，请从运行历史切换查看。
                </template>
            </small>
            <header>
                <el-segmented
                    v-model="panel"
                    aria-label="结果视图"
                    :options="['测试用例', '指标面板', '失败分析']" />
                <strong v-if="panel === '测试用例'">
                    测试用例 · {{ rows.length }}
                </strong>
                <el-segmented
                    v-if="panel === '测试用例'"
                    v-model="filter"
                    aria-label="筛选执行状态"
                    :options="filters" />
            </header>
            <eval-failures
                v-if="panel === '失败分析'"
                :key="current.id"
                :rows="rows"
                @debug="(result) => (detail = { result, run: current! })">
                <eval-analysis
                    v-if="canAnalyze"
                    :agent-id="agentId"
                    :logic="logic"
                    :run-id="current.id" />
            </eval-failures>
            <template v-else-if="panel === '指标面板'">
                <div
                    v-if="experiment"
                    class="ont-combinations">
                    <header>
                        <strong>实验组合对比</strong>
                        <el-select
                            v-if="dimensionsAvailable.length"
                            v-model="groupBy"
                            aria-label="实验分组依据"
                            placeholder="分组依据"
                            clearable
                            value-on-clear="">
                            <el-option
                                label="不分组"
                                value="" />
                            <el-option
                                v-for="d in dimensionsAvailable"
                                :key="d.label"
                                :label="d.label"
                                :value="d.label" />
                        </el-select>
                    </header>
                    <small v-if="groupBy">
                        仅汇总当前实验中已加载的运行。相同用例在每次运行中单独计数。点击运行查看对应测试用例。
                    </small>
                    <template
                        v-for="group in groups"
                        :key="group.name">
                        <div
                            v-if="group.name"
                            class="ont-aggregate">
                            <strong>
                                {{ group.name }} ·
                                {{ group.runs.length }} 次运行
                            </strong>
                            <span
                                v-for="(metric, name) in metrics(...group.runs)"
                                :key="name">
                                {{ name }} {{ metric }}
                            </span>
                        </div>
                        <button
                            v-for="run in group.runs"
                            :key="run.id"
                            type="button"
                            :aria-pressed="run.id === first"
                            @click="openCombination(run.id)">
                            <span>{{ run.variant }}</span>
                            <span
                                v-for="(metric, name) in metrics(run)"
                                :key="name">
                                {{ name }} {{ metric }}
                            </span>
                        </button>
                    </template>
                </div>
                <eval-metrics
                    :runs="selected"
                    @debug="(run, result) => (detail = { run, result })" />
            </template>
            <ont-data-table
                v-else
                :data="filtered"
                row-key="key"
                size="small"
                empty-text="没有符合筛选条件的测试用例"
                @cell-mouse-enter="showDebug"
                @cell-mouse-leave="hovered = ''"
                @row-dblclick="debug">
                <column
                    label="用例 / 迭代"
                    min-width="145">
                    <template #default="{ row }">
                        <strong>
                            用例 {{ row.result.caseNumber }} · 第
                            {{ row.result.iteration }} 次
                        </strong>
                        <small class="ont-question">
                            {{
                                row.item
                                    ? 'inputs' in row.item
                                        ? row.item.name
                                        : row.item.question
                                    : '旧修订未保留问题'
                            }}
                        </small>
                    </template>
                </column>
                <column
                    v-for="(run, index) in selected"
                    :key="run.id"
                    :label="caption(index) + ' · V' + run.release"
                    min-width="220">
                    <template #default="{ row }">
                        <eval-outcome
                            v-if="row.pair[index]"
                            :result="row.pair[index].result"
                            :item="row.item"
                            :class="{
                                'ont-changed': row.pair[index].changed,
                            }" />
                        <div v-else>本次未运行</div>
                    </template>
                </column>
                <column
                    label="调试"
                    width="92"
                    fixed="right">
                    <template #default="{ row }">
                        <el-button
                            v-for="entry in row.available"
                            :key="entry.run.id"
                            link
                            type="primary"
                            class="ont-debug"
                            :class="{ 'ont-hovered': hovered === row.key }"
                            :aria-label="
                                (entry.index
                                    ? '调试' + caption(entry.index)
                                    : '调试') +
                                '用例 ' +
                                row.result.caseNumber +
                                ' 第 ' +
                                row.result.iteration +
                                ' 次'
                            "
                            @dblclick.stop
                            @click.stop="detail = entry">
                            <template #icon>
                                <ont-icon name="lucide:bug" />
                            </template>
                            {{ entry.index ? caption(entry.index) : '调试' }}
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
        </div>
        <eval-debug
            v-if="detail"
            :agent-id="agentId"
            :logic="logic"
            :run="detail.run"
            :item="question(detail.run, detail.result)"
            :result="detail.result"
            @close="detail = undefined" />
    </div>
</template>
<script setup lang="ts">
import { ref, computed, shallowRef, defineAsyncComponent } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElSegmented,
    ElTableColumn,
    ElEmpty,
} from 'element-plus'
import {
    formatRecordTime,
    recordCreator,
    OntDataTable,
    OntIcon,
} from '@ontoaxis/ui'
import {
    outcomes,
    type EvalRun,
    type Evaluation,
    type LogicSuite,
    type EvalResult,
} from './eval-api'
import { useEvalHistory, downloadResults } from './use-eval-history'
import { dimensions, groupRuns, metrics } from './experiment-summary'
import EvalAnalysis from './eval-analysis.vue'
import EvalFailures from './eval-failures.vue'
import EvalMetrics from './eval-metrics.vue'
import EvalOutcome from './eval-outcome.vue'
const EvalDebug = defineAsyncComponent(() => import('./eval-debug.vue'))

const { value, agentId, logic, initialRun, canAnalyze } = defineProps<{
    canAnalyze?: boolean
    initialRun?: string
    value: Evaluation | LogicSuite
    agentId: string
    logic?: boolean
}>()
const target = computed(() => (logic ? '函数' : '助手'))
type Entry = { run: EvalRun; result: EvalResult }
const detail = shallowRef<Entry>()
const first = ref(initialRun || value.runs[0]?.id || ''),
    comparisons = ref<string[]>([]),
    filter = ref('ALL')
const { all, loading, hasMore, load, error } = useEvalHistory(
    agentId,
    !!logic,
    () => value.runs,
    initialRun
)
const current = computed(() => all.value.find((r) => r.id === first.value))
const experiment = ref(current.value?.experimentId ?? '')
const runs = computed(() =>
    all.value.filter(
        (r) => !experiment.value || r.experimentId === experiment.value
    )
)
const options = computed(() =>
    runs.value.filter(
        (r) => r.id !== first.value && r.version === current.value?.version
    )
)
const groupBy = ref('')
const dimensionsAvailable = computed(() => dimensions(runs.value))
const groups = computed(() =>
    groupRuns(
        runs.value,
        dimensionsAvailable.value.find((d) => d.label === groupBy.value)
    )
)
function clearExperiment() {
    experiment.value = ''
    groupBy.value = ''
}
function openCombination(id: string) {
    choose(id)
    if (groupBy.value) {
        filter.value = 'ALL'
        panel.value = '测试用例'
    }
}
function compare(ids?: string | string[]) {
    comparisons.value = Array.isArray(ids) ? ids.slice(0, 3) : ids ? [ids] : []
}
function compareExperiment() {
    comparisons.value = options.value.slice(0, 3).map((r) => r.id)
}
if (experiment.value) compareExperiment()
function isolate(run: EvalRun) {
    experiment.value = run.experimentId ?? ''
    compareExperiment()
}
const selected = computed(() =>
    [
        current.value,
        ...comparisons.value.map((id) =>
            options.value.find((r) => r.id === id)
        ),
    ].filter((r): r is EvalRun => !!r)
)
function caption(index: number) {
    return index === 0
        ? '当前'
        : selected.value.length > 2
          ? '对照 ' + index
          : '对照'
}
function choose(id: string) {
    if (first.value === id) return
    first.value = id
    comparisons.value = []
    filter.value = 'ALL'
}
function question(run: EvalRun, result: EvalResult) {
    return run.version === value.version
        ? value.cases[(result.caseNumber ?? 0) - 1]
        : undefined
}
function keyOf(result: EvalResult) {
    return result.caseNumber + '/' + result.iteration
}
const rows = computed(() => {
    const run = current.value
    if (!run) return []
    const runs = selected.value.map(
        (r) => new Map(r.results.map((v) => [keyOf(v), v]))
    )
    return run.results.map((result) => {
        const key = keyOf(result)
        const pair = selected.value.map((entry, index) => {
            const match = runs[index].get(key)
            return (
                match && {
                    run: entry,
                    result: match,
                    index,
                    changed: index > 0 && differs(result, match),
                }
            )
        })
        return {
            key,
            result,
            pair,
            item: question(run, result),
            available: pair.filter((entry) => entry !== undefined),
        }
    })
})
const comparisonOnly = computed(
    () =>
        selected.value.reduce((sum, r) => sum + r.results.length, 0) -
        rows.value.reduce((sum, row) => sum + row.available.length, 0)
)
type Row = (typeof rows.value)[number]
const Column = ElTableColumn<Row>
const hovered = ref('')
const panel = ref('测试用例')
function showDebug(row: Row) {
    hovered.value = row.key
}
function debug(row: Row) {
    detail.value = row.pair[0]
}
const filters = computed(() => [
    { label: '全部', value: 'ALL' },
    ...Object.entries(outcomes).map(([value, name]) => ({
        label:
            name +
            ' ' +
            rows.value.filter((r) => r.result.status === value).length,
        value,
    })),
])
const filtered = computed(() =>
    rows.value.filter(
        (r) => filter.value === 'ALL' || filter.value === r.result.status
    )
)
function label(run: EvalRun) {
    return (
        (run.variant ? run.variant + ' · ' : '') +
        target.value +
        ' V' +
        run.release +
        ' · 集 V' +
        run.version +
        ' · ' +
        formatRecordTime(run.startedAt) +
        ' · ' +
        run.id.slice(0, 8)
    )
}
function differs(a: EvalResult, b?: EvalResult) {
    return (
        !b ||
        a.status !== b.status ||
        a.score !== b.score ||
        a.errorCode !== b.errorCode ||
        a.answerMatched !== b.answerMatched ||
        a.toolsMatched !== b.toolsMatched ||
        a.citationMatched !== b.citationMatched
    )
}
</script>
<style scoped>
.ont-combinations {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;
}
.ont-aggregate {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
    background: var(--el-color-primary-light-9);
    padding: 10px 8px;
    margin-top: 8px;
    border-radius: var(--el-border-radius-base);
}
.ont-aggregate strong {
    flex: 1 1 200px;
    overflow-wrap: anywhere;
}
.ont-combinations button {
    cursor: pointer;
    background: var(--el-fill-color-lighter);
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    padding: 8px;
    text-align: left;
    display: flex;
    gap: 10px;
    flex-wrap: wrap;
    color: var(--el-text-color-regular);
}
.ont-combinations span:first-child {
    flex: 1 1 200px;
    overflow-wrap: anywhere;
}
.ont-combinations button[aria-pressed='true'],
.ont-combinations button:hover {
    border-color: var(--el-color-primary);
    color: var(--el-color-primary);
}

.ont-results {
    display: grid;
    grid-template-columns: 212px minmax(0, 1fr);
    gap: 20px;
}
aside {
    display: flex;
    flex-direction: column;
    gap: 6px;
}
nav {
    max-height: min(48dvh, 460px);
    overflow: auto;
    display: flex;
    flex-direction: column;
    gap: 6px;
}
nav button {
    background: transparent;
    color: var(--el-text-color-primary);
    text-align: left;
    cursor: pointer;
    border: 1px solid transparent;
    border-radius: var(--el-border-radius-base);
    padding: 10px 12px;
    display: grid;
    gap: 4px;
    font: inherit;
    overflow-wrap: anywhere;
}
nav button:hover {
    background: var(--el-fill-color-light);
}
nav button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    border-color: var(--el-color-primary-light-7);
    color: var(--el-color-primary);
}
.ont-analysis {
    min-width: 0;
    display: grid;
    gap: 12px;
    align-content: start;
    grid-template-columns: minmax(0, 1fr);
}
header,
section > div {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 8px;
}
header .el-select {
    width: min(340px, 100%);
}
.ont-metrics {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(350px, 100%), 1fr));
    gap: 10px;
}
section {
    background: var(--el-fill-color-light);
    padding: 12px;
    border-radius: var(--el-border-radius-base);
    overflow-wrap: anywhere;
}
dl {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(70px, 1fr));
    gap: 8px;
    margin: 10px 0;
}
dt,
small {
    font-size: var(--el-font-size-small);
    color: var(--el-text-color-regular);
}
dd {
    font-size: var(--el-font-size-large);
    margin: 6px 0 0;
    font-weight: 600;
}
.ont-question {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    overflow-wrap: anywhere;
}
.ont-changed {
    background: var(--el-color-warning-light-9);
}
.ont-debug {
    margin: 0;
    min-height: 26px;
}
@media (hover: hover) and (pointer: fine) {
    .ont-debug {
        opacity: 0;
    }
    .ont-hovered.ont-debug,
    .ont-debug:focus-visible,
    .ont-debug:focus-within {
        opacity: 1;
    }
}
@media (max-width: 960px) {
    .ont-results {
        grid-template-columns: minmax(0, 1fr);
    }
    nav {
        flex-direction: row;
    }
    nav button {
        min-width: 178px;
    }
}
</style>
