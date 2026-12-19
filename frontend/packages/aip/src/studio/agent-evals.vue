<template>
    <ont-management-dialog
        v-if="!discard"
        title="评估"
        :description="
            '助手发布版 V' +
            release +
            ' · 使用专用测试问题，避免录入真实客户信息。'
        "
        width="min(1180px,96vw)"
        :busy="busy"
        @close="close">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                v-if="!suite"
                link
                @click="load">
                重试
            </el-button>
            <el-button
                v-else-if="uncertain"
                link
                :disabled="busy || dirty"
                @click="refreshResults">
                刷新运行历史
            </el-button>
        </el-alert>
        <el-form
            v-if="suite"
            label-position="top"
            @submit.prevent>
            <header
                ref="heading"
                class="ont-tabs">
                <el-segmented
                    v-model="tab"
                    :options="['评估集', '运行结果']" />
                <small>
                    {{ suite.version ? '评估集 V' + suite.version : '尚未保存'
                    }}{{ dirty ? ' · 未保存修改' : '' }}
                </small>
                <el-button
                    v-if="canRun"
                    type="primary"
                    :disabled="!runnable"
                    :loading="executing"
                    @click="prepare(0)">
                    <template #icon><ont-icon name="lucide:play" /></template>
                    运行评估
                </el-button>
            </header>
            <eval-results
                :can-analyze="canRun"
                v-if="tab === '运行结果'"
                :key="suite.runs[0]?.id"
                :value="suite"
                :initial-run="initialResult"
                :agent-id="id" />
            <template v-else>
                <div class="ont-fields">
                    <el-form-item
                        label="评估集名称"
                        required>
                        <el-input
                            v-model="name"
                            maxlength="100"
                            :disabled="!editable || busy"
                            placeholder="例如，售后服务回归评估" />
                    </el-form-item>
                    <template v-if="canRun">
                        <el-form-item label="每个用例运行次数">
                            <el-input-number
                                v-model="iterations"
                                :min="1"
                                :max="3"
                                :precision="0"
                                :disabled="busy" />
                        </el-form-item>
                        <el-form-item label="每次模型调用的估算单价">
                            <el-input-number
                                v-model="price"
                                :min="0"
                                :max="999999.999999"
                                :precision="6"
                                :controls="false"
                                :disabled="busy" />
                        </el-form-item>
                    </template>
                </div>
                <p
                    v-if="canRun && enabled === false"
                    class="ont-form-note">
                    请先将此发布版启用为只读函数。
                </p>
                <div class="ont-suite">
                    <aside>
                        <header>
                            <strong>测试用例</strong>
                            <el-button
                                v-if="editable"
                                text
                                :disabled="busy || cases.length >= 8"
                                @click="importing = true">
                                批量录入
                            </el-button>
                        </header>
                        <eval-source-picker
                            v-if="editable"
                            :disabled="busy"
                            :inputs="['question']"
                            :remaining="8 - cases.length"
                            @append="appendSources" />
                        <nav aria-label="测试用例">
                            <button
                                v-for="(item, i) in cases"
                                :key="keys[i]"
                                type="button"
                                :aria-pressed="active === i"
                                :disabled="busy"
                                @click="active = i">
                                <small>
                                    用例 {{ i + 1 }}
                                    {{ caseIssue(item) ? ' · 待完善' : '' }}
                                </small>
                                <span>{{ item.question || '未填写问题' }}</span>
                            </button>
                        </nav>
                        <el-button
                            v-if="editable"
                            :disabled="busy || cases.length >= 8"
                            @click="add([parseEvalCase({ question: '' })])">
                            <template #icon>
                                <ont-icon name="lucide:plus" />
                            </template>
                            添加用例（{{ cases.length }}/8）
                        </el-button>
                    </aside>
                    <section v-if="cases[active]">
                        <header>
                            <strong>用例 {{ active + 1 }}</strong>
                            <el-button
                                v-if="canRun"
                                :disabled="!runnable"
                                @click="prepare(active + 1)">
                                运行此用例
                            </el-button>
                            <el-button
                                v-if="editable"
                                text
                                :disabled="busy"
                                @click="remove">
                                移除用例
                            </el-button>
                        </header>
                        <eval-case-editor
                            v-model="cases[active]"
                            :key="keys[active]"
                            :disabled="!editable || busy"
                            :references="sources" />
                    </section>
                    <el-empty
                        v-else
                        description="暂无测试用例" />
                </div>
                <details v-if="suite.audit">
                    <summary>评估集保存记录</summary>
                    <ont-record-details :record="suite" />
                </details>
            </template>
        </el-form>
        <el-skeleton
            v-else-if="busy"
            animated />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="close">
                关闭
            </el-button>
            <el-button
                v-if="editable && suite"
                :disabled="busy || invalid || !dirty"
                @click="save">
                保存评估集
            </el-button>
        </template>
    </ont-management-dialog>
    <eval-import
        v-if="importing"
        :remaining="8 - cases.length"
        @close="importing = false"
        @append="add" />
    <ont-management-dialog
        v-if="outbound && suite"
        title="确认评估范围"
        description="每个问题单独调用助手，可能产生多次模型调用。运行记录仅保留指标和检查结果。"
        :busy="busy"
        @close="outbound = undefined">
        <p>
            助手 {{ outbound.name }} V{{ release }} ·
            {{ outbound.model }}（提供商 V{{ outbound.providerVersion }}）
        </p>
        <p>
            将发送下列测试问题、助手指令、可见变量、固定知识摘录及只读工具结果。助手不会收到历史对话或用例的预期条件。
        </p>
        <p>
            固定知识 {{ outbound.references.length }} 条 · 可见变量
            {{
                outbound.variables
                    .filter((v) => v.visible)
                    .map((v) => v.name)
                    .join('、') || '无'
            }}
        </p>
        <p>
            可用工具 {{ outbound.tools.map((t) => t.name).join('、') || '无' }}
        </p>
        <p>
            每个用例运行 {{ iterations }} 次，共
            {{ selectedCases.length * iterations }} 次独立执行。
        </p>
        <ol>
            <li
                v-for="(item, i) in selectedCases"
                :key="i">
                <eval-source-note
                    v-if="item.source"
                    :source="item.source" />
                <template v-else>{{ item.question }}</template>
            </li>
        </ol>
        <grader-confirm
            v-if="judging.length"
            v-model="graderConfirmed"
            :cases="judging" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="outbound = undefined">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="!!judging.length && !graderConfirmed"
                @click="runAgentEvaluation">
                确认发送并运行
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="discard"
        title="放弃修改"
        message="关闭后未保存的评估集修改将丢失。"
        confirm-text="放弃修改"
        confirm-icon="lucide:trash-2"
        @close="discard = false"
        @confirm="emit('close')" />
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElEmpty,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElSegmented,
    ElSkeleton,
} from 'element-plus'
import {
    OntConfirmDialog,
    OntIcon,
    OntManagementDialog,
    OntRecordDetails,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import { path, readPublished, type Definition, type Reference } from './api'
import { functionStatus } from './run-api'
import {
    loadEvals,
    parseEvalCase,
    saveEvals,
    runEvals,
    type EvalCase,
    type Evaluation,
} from './eval-api'
import EvalCaseEditor from './eval-case-editor.vue'
import EvalSourcePicker from './eval-source.vue'
import EvalSourceNote from './eval-source-note.vue'
import type { EvalSource } from './eval-source'
import EvalImport from './eval-import.vue'
import { casePayload, caseIssue } from './eval-case'
import GraderConfirm from './grader-confirm.vue'
import EvalResults from './eval-results.vue'
const { id, release, operationPath, initialRun } = defineProps<{
    initialRun?: string
    id: string
    release: number
    operationPath?: string
}>()
const emit = defineEmits<{
    close: []
    dirty: [value: boolean]
    busy: [value: boolean]
}>()
const { can, canOperate } = usePermissions()
const editable = computed(() => canOperate(operationPath || path, 'update'))
const canRun = computed(
    () =>
        canOperate(operationPath || path, 'execute') &&
        can('system:llm-provider:execute')
)
const suite = shallowRef<Evaluation>(),
    outbound = shallowRef<Definition>()
const initialResult = ref(initialRun)
const controller = new AbortController()
const heading = ref<HTMLElement>()
const uncertain = ref(false)
const error = ref(''),
    tab = ref(initialRun ? '运行结果' : '评估集'),
    busy = ref(false),
    enabled = ref<boolean>(),
    discard = ref(false)
const name = ref(''),
    price = ref(0),
    cases = ref<EvalCase[]>([])
const iterations = ref(1),
    active = ref(0),
    importing = ref(false),
    executing = ref(false)
const keys = ref<number[]>([])
let nextKey = 0
const caseNumber = ref(0)
const sources = shallowRef<Reference[]>([])
const selectedCases = computed(
    () =>
        suite.value?.cases.filter(
            (_, i) => !caseNumber.value || i + 1 === caseNumber.value
        ) ?? []
)
const judging = computed(() =>
    selectedCases.value.filter((c) => c.matchMode === 'JUDGE')
)
const graderConfirmed = ref(false)
const dirty = computed(
    () =>
        !!suite.value &&
        (name.value !== suite.value.name ||
            JSON.stringify(cases.value) !== JSON.stringify(suite.value.cases))
)
const invalid = computed(
    () =>
        !name.value.trim() || !cases.value.length || cases.value.some(caseIssue)
)
const runnable = computed(
    () =>
        !busy.value &&
        canRun.value &&
        enabled.value &&
        !!suite.value?.version &&
        !invalid.value &&
        !dirty.value &&
        Number.isFinite(price.value) &&
        Number.isInteger(iterations.value) &&
        iterations.value > 0 &&
        iterations.value <= 3
)
watch(dirty, (changed) => emit('dirty', changed))
function appendSources(sources: EvalSource[]) {
    add(sources.map((source) => parseEvalCase({ source })))
}
function add(items: EvalCase[]) {
    if (!editable.value || busy.value || items.length + cases.value.length > 8)
        return
    active.value = cases.value.length
    cases.value.push(...items)
    keys.value.push(...items.map(() => ++nextKey))
    importing.value = false
}
function remove() {
    keys.value.splice(active.value, 1)
    cases.value.splice(active.value, 1)
    active.value = Math.max(0, Math.min(active.value, cases.value.length - 1))
}
function close() {
    if (!busy.value) {
        if (dirty.value) discard.value = true
        else emit('close')
    }
}
function sync(value: Evaluation) {
    suite.value = value
    name.value = value.name
    cases.value = structuredClone(value.cases)
    keys.value = value.cases.map(() => ++nextKey)
    active.value = Math.min(active.value, Math.max(value.cases.length - 1, 0))
}
async function perform(work: () => Promise<void>) {
    if (busy.value) return
    busy.value = true
    emit('busy', true)
    error.value = ''
    try {
        await work()
    } catch (e) {
        uncertain.value =
            executing.value &&
            (!(e instanceof HttpError) || e.status === 408 || e.status >= 500)
        error.value = uncertain.value
            ? '未能确认评估结果，请先刷新运行历史。请求超时或断连后评估可能仍在执行，重复运行会再次发送数据。'
            : failureMessage(e)
    } finally {
        busy.value = false
        emit('busy', false)
    }
}
function load() {
    void perform(async () => {
        const evaluation = await loadEvals(id, controller.signal)
        sync(evaluation)
        if (canRun.value)
            enabled.value = (
                await functionStatus(id, release, controller.signal)
            ).enabled
        if (editable.value && can('wiki:article:read'))
            sources.value = (
                await readPublished(id, release, controller.signal)
            ).references
    })
}
function refreshResults() {
    if (dirty.value) return
    void perform(async () => {
        const evaluation = await loadEvals(id, controller.signal)
        sync(evaluation)
        tab.value = '运行结果'
    })
}
function save() {
    if (!editable.value || !suite.value || invalid.value || !dirty.value) return
    const body = {
        name: name.value.trim(),
        version: suite.value.version,
        cases: cases.value.map(casePayload),
    }
    void perform(async () => {
        const saved = await saveEvals(id, body)
        return sync(saved)
    })
}
function prepare(number: number) {
    if (!runnable.value) return
    void perform(async () => {
        graderConfirmed.value = false
        caseNumber.value = number
        outbound.value = await readPublished(id, release, controller.signal)
    })
}
function runAgentEvaluation() {
    if (!runnable.value || !suite.value || !outbound.value) return
    if (judging.value.length && !graderConfirmed.value) return
    outbound.value = undefined
    const body = {
        ...(judging.value.length ? { graderConfirmed: true } : {}),
        version: suite.value.version,
        release,
        confirmed: true,
        pricePerCall: price.value,
        ...(caseNumber.value ? { caseNumber: caseNumber.value } : {}),
        ...(iterations.value > 1 ? { iterations: iterations.value } : {}),
    }
    initialResult.value = undefined
    executing.value = true
    void perform(async () => {
        const evaluationResult = await runEvals(id, body)
        sync(evaluationResult)
        tab.value = '运行结果'
    }).finally(() => {
        executing.value = false
    })
}
watch(
    [tab, error],
    () => {
        heading.value?.closest('.ont-dialog-content')?.scrollTo({ top: 0 })
    },
    { flush: 'post' }
)
onScopeDispose(() => controller.abort())
load()
</script>

<style scoped>
.ont-tabs {
    position: sticky;
    top: 0;
    background: var(--el-bg-color-overlay);
    z-index: 3;
    padding-bottom: 12px;
    margin-bottom: 4px;
}
header {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
header .el-button {
    margin: 0;
}
.ont-tabs small,
header strong {
    margin-right: auto;
}
.ont-fields {
    display: flex;
    gap: 20px;
    flex-wrap: wrap;
    align-items: flex-start;
}
.ont-fields > :first-child {
    flex: 1;
    min-width: min(275px, 100%);
}
.ont-suite {
    display: grid;
    grid-template-columns: 240px minmax(0, 1fr);
    gap: 22px;
    margin: 6px 0 16px;
}
aside {
    display: flex;
    flex-direction: column;
    gap: 10px;
    padding-right: 16px;
    border-right: 1px solid var(--el-border-color-lighter);
}
section header {
    margin-bottom: 12px;
}
nav {
    display: grid;
    gap: 4px;
    grid-template-columns: minmax(0, 1fr);
    max-height: 310px;
    overflow: auto;
}
nav button {
    display: grid;
    gap: 6px;
    text-align: left;
    cursor: pointer;
    background: transparent;
    color: var(--el-text-color-primary);
    border: 1px solid transparent;
    border-radius: var(--el-border-radius-base);
    padding: 10px;
    font: inherit;
}
nav button:hover {
    background: var(--el-fill-color-light);
}
nav button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    border-color: var(--el-color-primary-light-7);
    color: var(--el-color-primary);
}
nav span {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
small,
summary {
    color: var(--el-text-color-regular);
}
summary {
    cursor: pointer;
}
li,
p {
    overflow-wrap: anywhere;
}
@media (max-width: 820px) {
    .ont-suite {
        grid-template-columns: minmax(0, 1fr);
    }
    aside {
        border: none;
        padding: 0;
    }
    nav {
        display: flex;
    }
    nav button {
        min-width: 154px;
    }
    .ont-fields {
        gap: 0 12px;
    }
}
</style>
