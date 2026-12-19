<template>
    <section
        v-if="inline"
        class="ont-panel">
        <el-skeleton
            v-if="!suite && busy"
            animated />
        <el-alert
            v-if="error && !opened"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                v-if="!suite"
                link
                @click="load">
                重试
            </el-button>
        </el-alert>
        <template v-if="suite">
            <strong>{{ suite.name || 'AIP Evals' }}</strong>
            <small>函数 V{{ release }} · {{ suite.cases.length }} 条用例</small>
            <p v-if="!suite.version">
                从预览添加测试用例，或点击步骤旁的烧瓶评估中间输出。
            </p>
            <el-button @click="openEditor()">
                {{
                    suite.version
                        ? editable
                            ? '编辑测试用例'
                            : '查看测试用例'
                        : '设置评估集'
                }}
            </el-button>
            <div
                v-for="(item, index) in suite.cases"
                :key="index"
                class="ont-row">
                <button
                    type="button"
                    @click="openEditor(index)">
                    {{ item.name }}
                    <small>{{ item.block || '最终输出' }}</small>
                </button>
                <el-button
                    v-if="canRun"
                    text
                    :disabled="!runnable"
                    :aria-label="'运行用例 ' + (index + 1)"
                    @click="prepare(index + 1)">
                    <ont-icon name="lucide:play" />
                </el-button>
            </div>
            <el-alert
                v-if="issue && suite.version"
                type="warning"
                :title="issue"
                :closable="false" />
            <div class="ont-footer">
                <el-button
                    v-if="canRun"
                    type="primary"
                    :disabled="!runnable || tooMany"
                    @click="prepare(0)">
                    {{ plan ? '运行实验' : '运行评估集' }}
                </el-button>
                <el-button @click="openResults">运行结果</el-button>
            </div>
        </template>
    </section>
    <ont-management-dialog
        v-if="opened"
        title="函数评估"
        :description="
            (definition?.name || 'AIP Logic') + ' · 发布版 V' + release
        "
        width="min(1220px,97vw)"
        :busy="busy"
        @close="close">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                v-if="!suite"
                link
                @click="load">
                重试
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="!suite && busy"
            animated />
        <template v-if="suite && definition">
            <div class="ont-toolbar">
                <el-segmented
                    v-model="tab"
                    aria-label="函数评估视图"
                    :options="['评估集', '运行结果']"
                    :disabled="busy" />
                <small v-if="suite.version">
                    评估集 V{{ suite.version }} · 基于函数 V{{ suite.release }}
                    创建
                </small>
                <el-button
                    v-if="allowExperiments"
                    :disabled="!runnable"
                    @click="configuring = true">
                    运行配置
                </el-button>
                <small v-if="plan">
                    实验 · {{ plan.name }} · {{ totalRuns(plan) }} 组组合
                </small>
                <el-button
                    v-if="!dirty"
                    link
                    type="primary"
                    :disabled="busy"
                    @click="load">
                    刷新运行历史
                </el-button>
            </div>
            <el-alert
                v-if="tooMany"
                title="实验最多执行 24 次，请减少组合、用例或迭代次数。"
                type="warning"
                :closable="false" />
            <slot name="tools" />
            <template v-if="tab === '评估集'">
                <el-form
                    label-position="top"
                    :disabled="busy || !editable"
                    @submit.prevent>
                    <el-form-item
                        label="评估集名称"
                        required>
                        <el-input
                            v-model="name"
                            maxlength="100"
                            placeholder="输入评估集名称" />
                    </el-form-item>
                    <div class="ont-editor">
                        <aside>
                            <div class="ont-heading">
                                <strong>
                                    测试用例 · {{ cases.length }} / 8
                                </strong>
                                <el-button
                                    v-if="editable"
                                    link
                                    type="primary"
                                    :disabled="cases.length >= 8"
                                    @click="add()">
                                    添加用例
                                </el-button>
                            </div>
                            <eval-source-picker
                                v-if="editable"
                                :inputs="definition.inputs"
                                :remaining="availableSources"
                                :disabled="busy"
                                @append="appendSources" />
                            <button
                                v-for="(c, i) in cases"
                                :key="i"
                                type="button"
                                :aria-pressed="active === i"
                                @click="active = i">
                                {{ i + 1 }} · {{ c.name || '未命名用例' }}
                                <small>{{ c.block || '最终输出' }}</small>
                            </button>
                        </aside>
                        <section
                            v-if="item"
                            :key="active">
                            <div class="ont-heading">
                                <strong>用例 {{ active + 1 }}</strong>
                                <el-button
                                    v-if="editable"
                                    link
                                    type="danger"
                                    @click="remove">
                                    删除用例
                                </el-button>
                            </div>
                            <el-form-item
                                label="用例名称"
                                required>
                                <el-input
                                    v-model="item.name"
                                    maxlength="100"
                                    placeholder="输入便于识别的名称" />
                            </el-form-item>
                            <strong>函数输入</strong>
                            <eval-source-note
                                v-if="item.source"
                                :source="item.source" />
                            <div
                                v-else
                                class="ont-fields">
                                <el-form-item
                                    v-for="input in definition.inputs"
                                    :key="input"
                                    :label="input">
                                    <el-input
                                        v-model="item.inputs[input]"
                                        type="textarea"
                                        :maxlength="2000"
                                        placeholder="输入测试值，留空表示空文本" />
                                </el-form-item>
                                <small v-if="!definition.inputs.length">
                                    函数未定义输入
                                </small>
                            </div>
                            <el-button
                                v-if="
                                    editable &&
                                    !item.source &&
                                    incompatible(item)
                                "
                                link
                                type="primary"
                                @click="remap(item)">
                                按当前版本重新映射输入
                            </el-button>
                            <strong>评估器</strong>
                            <div class="ont-fields">
                                <el-form-item label="评估输出">
                                    <el-select
                                        v-model="item.block"
                                        placeholder="最终输出">
                                        <el-option
                                            label="最终输出"
                                            value="" />
                                        <el-option-group label="中间参数">
                                            <el-option
                                                v-for="block in definition.blocks"
                                                :key="block.name"
                                                :value="block.name"
                                                :label="
                                                    block.name +
                                                    ' · ' +
                                                    kinds[block.kind]
                                                " />
                                        </el-option-group>
                                    </el-select>
                                </el-form-item>
                                <eval-text-fields
                                    v-model="cases[active]"
                                    :disabled="busy || !editable" />
                            </div>
                        </section>
                        <el-empty
                            v-else
                            description="暂无测试用例" />
                    </div>
                </el-form>
                <el-alert
                    v-if="issue"
                    :title="issue"
                    type="warning"
                    :closable="false" />
            </template>
            <eval-results
                :can-analyze="canRun"
                v-else
                :key="suite.runs[0]?.id"
                :value="suite"
                :initial-run="initialResult"
                :agent-id="id"
                logic />
        </template>
        <template #footer>
            <div class="ont-footer">
                <template v-if="canRun && suite">
                    <label>
                        每例次数
                        <el-input-number
                            v-model="iterations"
                            aria-label="每个用例运行次数"
                            :min="1"
                            :max="3"
                            :precision="0"
                            size="small"
                            :disabled="busy" />
                    </label>
                    <label>
                        模型单价
                        <el-input-number
                            v-model="price"
                            aria-label="模型单价"
                            :min="0"
                            :max="999999"
                            :precision="6"
                            :controls="false"
                            size="small"
                            :disabled="busy" />
                    </label>
                </template>
                <el-button
                    :disabled="busy"
                    @click="close">
                    关闭
                </el-button>
                <el-button
                    v-if="editable && tab === '评估集' && suite"
                    :disabled="busy || !dirty || !!issue"
                    @click="save">
                    保存评估集
                </el-button>
                <el-button
                    v-if="canRun && item && tab === '评估集'"
                    :disabled="!runnable"
                    @click="prepare(active + 1)">
                    运行此用例
                </el-button>
                <el-button
                    v-if="canRun && suite"
                    type="primary"
                    :loading="executing"
                    :disabled="!runnable || tooMany"
                    @click="prepare(0)">
                    {{ plan ? '运行实验' : '运行评估集' }}
                </el-button>
            </div>
        </template>
    </ont-management-dialog>
    <experiment-options
        v-if="configuring"
        :blocks="blocks"
        :iterations="iterations"
        :count="cases.length"
        :value="plan"
        @close="configuring = false"
        @apply="apply" />
    <ont-confirm-dialog
        v-if="discard"
        title="放弃更改"
        message="评估集有未保存的修改，确定放弃吗？"
        confirm-icon="lucide:trash-2"
        confirm-text="放弃更改"
        @close="discard = false"
        @confirm="dismiss" />
    <ont-management-dialog
        v-if="confirming && definition"
        title="确认评估范围"
        save-text="确认发送并运行"
        :save-disabled="!!judging.length && !graderConfirmed"
        :busy="busy"
        @save="runLogicEvaluation"
        @close="confirming = false">
        <strong>
            {{ definition.name }} V{{ release }} · {{ selected.length }} 条用例
            × {{ iterations }} 次
            <template v-if="experiment">
                × {{ totalRuns(experiment) }} 组组合
            </template>
            ，共
            {{ selected.length * iterations * totalRuns(experiment) }} 次执行
        </strong>
        <p>
            每次执行完整函数。模型将收到指令和绑定变量。助手还可使用已配置的知识和只读工具。请核对测试数据与外发范围。
        </p>
        <experiment-preview
            v-if="experiment"
            :plan="experiment" />
        <p
            v-for="b in definition.blocks"
            :key="b.name">
            {{ b.name }} · {{ kinds[b.kind] }}
            <template
                v-if="
                    experiment?.block === b.name ||
                    experiment?.layers?.some((l) => l.block === b.name)
                ">
                使用以上组合替换模型和指令
            </template>
            <template v-else>
                {{ b.model || b.resourceId }}
                {{ b.version ? 'V' + b.version : '' }}
                <br />
                {{ b.prompt }}
            </template>
            <span
                v-for="(source, key) in b.bindings"
                :key="key">
                {{ key }} ← {{ source }}
            </span>
        </p>
        <article
            v-for="(c, i) in selected"
            :key="i">
            <strong>{{ c.name }} · {{ c.block || '最终输出' }}</strong>
            <eval-source-note
                v-if="c.source"
                :source="c.source" />
            <p
                v-for="(v, k) in c.inputs"
                :key="k">
                {{ k }} · {{ v || '（空文本）' }}
            </p>
        </article>
        <grader-confirm
            v-if="judging.length"
            v-model="graderConfirmed"
            :cases="judging" />
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElOptionGroup,
    ElInputNumber,
    ElEmpty,
    ElSegmented,
    ElButton,
    ElSkeleton,
    ElAlert,
} from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { evaluatorIssue } from '../studio/eval-case'
import EvalSourcePicker from '../studio/eval-source.vue'
import EvalSourceNote from '../studio/eval-source-note.vue'
import type { EvalSource } from '../studio/eval-source'
import EvalTextFields from '../studio/eval-text-fields.vue'
import GraderConfirm from '../studio/grader-confirm.vue'
import EvalResults from '../studio/eval-results.vue'
import type { LogicCase, LogicSuite } from '../studio/eval-api'
import { readFunction, type Definition, path, kinds } from './api'
import ExperimentPreview from './experiment-preview.vue'
import ExperimentOptions from './experiment-options.vue'
import {
    loadSuite,
    saveSuite,
    runSuite,
    runExperiment,
    totalRuns,
    type Plan,
    type Seed,
} from './eval-api'
const { id, release, inline, seed, initialRun } = defineProps<{
    initialRun?: string
    id: string
    release: number
    inline?: boolean
    seed?: Seed
    operationPath?: string
}>()
const emit = defineEmits<{
    busy: [value: boolean]
    dirty: [value: boolean]
    close: []
    consumed: []
}>()
const { can, canOperate } = usePermissions()
const editable = computed(() => canOperate(path, 'update')),
    canRun = computed(() => canOperate(path, 'execute'))
const definition = shallowRef<Definition>(),
    suite = shallowRef<LogicSuite>(),
    cases = ref<LogicCase[]>([])
const tab = ref(initialRun ? '运行结果' : '评估集'),
    error = ref(''),
    name = ref(''),
    active = ref(0),
    busy = ref(false),
    discard = ref(false),
    opened = ref(!inline),
    confirming = ref(false),
    executing = ref(false)
const iterations = ref(1),
    price = ref(0),
    caseNumber = ref(0)
const item = computed(() => cases.value[active.value])
const dirty = computed(
    () =>
        !!suite.value &&
        (name.value !== suite.value.name ||
            JSON.stringify(cases.value) !== JSON.stringify(suite.value.cases))
)
const selected = computed(
    () =>
        suite.value?.cases.filter(
            (_, i) => !caseNumber.value || caseNumber.value === i + 1
        ) ?? []
)
const judging = computed(() =>
    selected.value.filter((c) => c.matchMode === 'JUDGE')
)
const graderConfirmed = ref(false)
const initialResult = ref(initialRun)
const configuring = ref(false),
    plan = shallowRef<Plan>()
const blocks = computed(
    () => definition.value?.blocks.filter((b) => b.kind === 'LLM') ?? []
)
const allowExperiments = computed(
    () =>
        blocks.value.length > 0 &&
        editable.value &&
        canRun.value &&
        can('system:llm-provider:execute')
)
const tooMany = computed(
    () =>
        !!plan.value &&
        cases.value.length * iterations.value * totalRuns(plan.value) > 24
)
const experiment = computed(() =>
    caseNumber.value === 0 ? plan.value : undefined
)
function apply(value?: Plan) {
    plan.value = value
    configuring.value = false
}
const controller = new AbortController()
function incompatible(c: LogicCase) {
    const inputs = definition.value?.inputs ?? []
    const values = c.source?.bindings ?? c.inputs
    return (
        Object.keys(values).length !== inputs.length ||
        inputs.some((k) => !Object.hasOwn(values, k))
    )
}
function remap(c: LogicCase) {
    c.inputs = Object.fromEntries(
        (definition.value?.inputs ?? []).map((k) => [k, c.inputs[k] ?? ''])
    )
}
const issue = computed(() => {
    if (!name.value.trim() || !cases.value.length)
        return '请输入评估集名称并添加测试用例。'
    for (const [i, c] of cases.value.entries()) {
        const label = '用例 ' + (i + 1) + ' · '
        if (!c.name.trim()) return label + '请填写名称。'
        if (incompatible(c))
            return (
                label +
                (c.source
                    ? '请按当前函数版本重新生成集合用例。'
                    : '输入与当前函数版本不一致。请重新映射。')
            )
        if (
            c.block &&
            !definition.value?.blocks.some((b) => b.name === c.block)
        )
            return label + '中间参数已失效，请重新选择。'
        const problem = evaluatorIssue(c)
        if (problem) return label + problem
    }
    return ''
})
const runnable = computed(
    () =>
        !!suite.value?.version &&
        !dirty.value &&
        !busy.value &&
        canRun.value &&
        !issue.value &&
        Number.isInteger(iterations.value) &&
        iterations.value >= 1 &&
        iterations.value <= 3 &&
        Number.isFinite(price.value)
)
watch(dirty, (v) => emit('dirty', v))
watch(busy, (v) => emit('busy', v))
// 首次打开编辑器时会自动创建一个空白样例。仅当样例仍未编辑时，允许集合用例替换它。
const initialCase = ref('')
const replaceInitial = computed(
    () =>
        !!initialCase.value &&
        cases.value.length === 1 &&
        JSON.stringify(cases.value[0]) === initialCase.value
)
const availableSources = computed(() =>
    replaceInitial.value ? 8 : 8 - cases.value.length
)
function sync(value: LogicSuite) {
    initialCase.value = ''
    suite.value = value
    name.value = value.name
    cases.value = structuredClone(value.cases)
    active.value = Math.min(active.value, Math.max(0, cases.value.length - 1))
}
function openEditor(i = 0) {
    opened.value = true
    active.value = i
    tab.value = '评估集'
    if (!cases.value.length && editable.value) {
        add()
        initialCase.value = JSON.stringify(cases.value[0])
    }
}
function openResults() {
    opened.value = true
    tab.value = '运行结果'
}
function appendSources(sources: EvalSource[]) {
    if (
        !sources.length ||
        !editable.value ||
        busy.value ||
        sources.length > availableSources.value
    )
        return
    if (replaceInitial.value) cases.value.splice(0, 1)
    initialCase.value = ''
    const first = cases.value.length
    for (const source of sources) add(undefined, source)
    active.value = first
}
function add(sample?: Seed, source?: EvalSource) {
    if (!editable.value || !definition.value) return
    if (cases.value.length >= 8) {
        error.value = '已达 8 条用例上限，请先删除一条。'
        return
    }
    if (!name.value)
        name.value = (definition.value.name + ' 评估').slice(0, 100)
    const c: LogicCase = {
        source,
        name: source
            ? '集合样本 ' + source.row
            : '测试用例 ' + (cases.value.length + 1),
        inputs: sample?.inputs ?? {},
        block: sample?.block ?? '',
        expected: sample?.expected ?? '',
        matchMode: 'EXACT',
        ignoreCase: false,
        ignoreWhitespace: false,
        threshold: 0,
    }
    if (!source) remap(c)
    cases.value.push(c)
    active.value = cases.value.length - 1
}
function consume() {
    if (!seed || !suite.value || !definition.value) return
    opened.value = true
    tab.value = '评估集'
    add(seed)
    emit('consumed')
}
watch(() => seed, consume)
function remove() {
    initialCase.value = ''
    cases.value.splice(active.value, 1)
    active.value = Math.max(0, active.value - 1)
}
function close() {
    if (busy.value) return
    if (dirty.value) discard.value = true
    else dismiss()
}
function dismiss() {
    discard.value = false
    if (!inline) {
        emit('close')
        return
    }
    if (suite.value) sync(suite.value)
    opened.value = false
    error.value = ''
}
async function perform(action: () => Promise<void>) {
    if (busy.value) return
    error.value = ''
    busy.value = true
    try {
        await action()
    } catch (e) {
        if (!controller.signal.aborted)
            error.value =
                failureMessage(e) +
                (executing.value
                    ? ' 请先刷新运行历史，确认是否已完成后再重试。'
                    : '')
    } finally {
        busy.value = false
    }
}
function load() {
    void perform(async () => {
        const [detail, value] = await Promise.all([
            readFunction(id, release, controller.signal),
            loadSuite(id, controller.signal),
        ])
        if (!detail.summary.published || detail.summary.version !== release)
            throw new Error('Unpublished function')
        definition.value = detail.definition
        sync(value)
        consume()
    })
}
function save() {
    if (!suite.value || issue.value || !dirty.value || !editable.value) return
    const body = {
        version: suite.value.version,
        release,
        name: name.value,
        cases: cases.value,
    }
    void perform(async () => {
        const saved = await saveSuite(id, body)
        return sync(saved)
    })
}
function prepare(number: number) {
    if (
        !runnable.value ||
        (!number && plan.value && (!allowExperiments.value || tooMany.value))
    )
        return
    graderConfirmed.value = false
    caseNumber.value = number
    confirming.value = true
}
function runLogicEvaluation() {
    if (!runnable.value || !suite.value || !confirming.value) return
    if (judging.value.length && !graderConfirmed.value) return
    if (experiment.value && (!allowExperiments.value || tooMany.value)) return
    confirming.value = false
    initialResult.value = undefined
    executing.value = true
    openResults()
    const body = {
        release,
        version: suite.value.version,

        iterations: iterations.value,
        pricePerCall: price.value,
        confirmed: true,
        ...(judging.value.length ? { graderConfirmed: true } : {}),
    }
    const variant = experiment.value
    void perform(async () => {
        const updated = variant
            ? await runExperiment(id, { ...body, ...variant })
            : await runSuite(id, { ...body, caseNumber: caseNumber.value })
        sync(updated)
    }).finally(() => (executing.value = false))
}
onScopeDispose(() => controller.abort())
load()
</script>
<style scoped>
.ont-panel {
    display: flex;
    flex-direction: column;
    gap: 12px;
    flex: 1;
    min-height: 0;
    padding: 14px;
    overflow: auto;
}
.ont-panel > .ont-footer {
    margin-top: auto;
}
.ont-heading,
.ont-toolbar,
.ont-footer,
.ont-row {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
.ont-heading,
.ont-row {
    justify-content: space-between;
    margin-bottom: 12px;
}
.ont-footer {
    justify-content: flex-end;
}
.ont-toolbar {
    margin: 8px 0 16px;
}
.ont-editor {
    display: grid;
    grid-template-columns: minmax(190px, 24%) 1fr;
    border: 1px solid var(--el-border-color);
    border-radius: 6px;
    overflow: hidden;
    margin-bottom: 10px;
}
aside,
section {
    min-width: 0;
    padding: 16px;
}
aside {
    background: var(--el-fill-color-lighter);
    border-right: 1px solid var(--el-border-color);
}
.ont-fields {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
    margin-top: 12px;
}
aside button[type='button']:not(.el-button),
.ont-row button:not(.el-button) {
    display: block;
    padding: 10px;
    width: 100%;
    border: 0;
    border-radius: 4px;
    cursor: pointer;
    color: inherit;
    text-align: left;
    background: transparent;
    overflow-wrap: anywhere;
}
.ont-row button:not(.el-button) {
    flex: 1;
    min-width: 0;
}
aside button[aria-pressed='true'],
aside button:hover,
.ont-row button:hover {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
small {
    display: block;
    color: var(--el-text-color-secondary);
    line-height: 1.65;
}
p,
article {
    line-height: 1.5;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
@media (max-width: 780px) {
    .ont-editor,
    .ont-fields {
        grid-template-columns: minmax(0, 1fr);
    }
    aside {
        max-height: 170px;
        overflow: auto;
    }
}
</style>
