<template>
    <section
        class="ont-debugger"
        aria-label="调试器">
        <header>
            <strong>调试器</strong>
            <el-button
                v-if="result"
                link
                type="primary"
                @click="expanded = !expanded">
                {{ expanded ? '全部收起' : '全部展开' }}
            </el-button>
        </header>
        <div class="ont-scroll">
            <p v-if="running">正在执行步骤，完成后显示结果。</p>
            <template v-else-if="result">
                <template v-if="result.edits?.length">
                    <h4>拟议变更 · {{ result.edits.length }}</h4>
                    <edit-summary :edits="result.edits" />
                </template>
                <details
                    v-for="step in result.steps"
                    :key="step.name"
                    :open="expanded">
                    <summary>{{ step.name }} · {{ step.elapsedMs }} ms</summary>
                    <el-button
                        link
                        type="primary"
                        @click="emit('locate', step.name)">
                        定位步骤
                    </el-button>
                    <pre>{{ step.value || '（空文本）' }}</pre>
                </details>
            </template>
            <template v-else>
                <p>运行后可逐步查看输出和耗时。</p>
                <el-button
                    v-for="b in draft.blocks"
                    :key="b.name"
                    class="ont-jump"
                    text
                    bg
                    @click="emit('locate', b.name)">
                    {{ kinds[b.kind] }} · {{ b.name }}
                </el-button>
            </template>
        </div>
    </section>
    <section class="ont-run-panel">
        <header class="ont-mode">
            <el-segmented
                v-model="mode"
                :disabled="running || evaluating || committing"
                aria-label="函数面板"
                :options="['预览', '评估']"
                size="small" />
            <el-button
                link
                @click="history = true">
                运行历史
            </el-button>
        </header>
        <template v-if="mode === '评估'">
            <logic-evals
                v-if="published"
                :key="published"
                :id="id"
                :release="published"
                inline
                :seed="seed"
                @consumed="seed = undefined"
                @busy="setEvalBusy"
                @dirty="emit('evalDirty', $event)" />
            <p
                v-else
                class="ont-hint">
                仅可评估已发布版本。请先保存并发布当前配置，或通过「查看版本」打开已发布的修订。
            </p>
        </template>
        <template v-else>
            <header>
                <strong>
                    {{ release ? '运行发布版 V' + release : '试跑' }}
                </strong>
                <el-button
                    link
                    type="primary"
                    :disabled="running || committing"
                    @click="clear">
                    清空
                </el-button>
            </header>
            <div class="ont-scroll">
                <h4>函数输入</h4>
                <small v-if="!draft.inputs.length">未定义输入</small>
                <el-form
                    label-position="top"
                    size="small"
                    @submit.prevent>
                    <el-form-item
                        v-for="name in draft.inputs"
                        :key="name"
                        :label="name">
                        <el-input
                            :model-value="values.get(name) ?? ''"
                            type="textarea"
                            maxlength="2000"
                            placeholder="输入文本"
                            :disabled="running || committing"
                            @update:model-value="(v) => input(name, v)" />
                    </el-form-item>
                </el-form>
                <h4>函数输出 · {{ outputs[draft.outputType] }}</h4>
                <details v-if="result && draft.outputType === 'EDITS'">
                    <summary>
                        查看 {{ result.edits?.length ?? 0 }} 项变更的 JSON
                    </summary>
                    <pre class="ont-output">{{ result.value }}</pre>
                </details>
                <pre
                    v-else-if="result"
                    class="ont-output"
                    >{{ result.value || '（空文本）' }}</pre>
                <small v-else>{{ problem || '等待运行' }}</small>
                <template v-if="result?.edits?.length">
                    <template v-if="committed.length">
                        <el-alert
                            type="success"
                            :closable="false"
                            title="已提交本体编辑" />
                        <edit-summary :edits="committed" />
                    </template>
                    <el-button
                        v-else-if="canCommit"
                        type="primary"
                        plain
                        @click="confirming = true">
                        核对并提交 {{ result.edits.length }} 项变更
                    </el-button>
                    <p v-else-if="!error">
                        仅预览，可在调试器中查看拟议变更。正式提交请通过「查看版本」运行发布版，需审批的动作仅可预览。
                    </p>
                </template>
                <el-alert
                    v-if="error"
                    type="error"
                    :title="error"
                    :closable="false" />
                <div class="ont-output-actions">
                    <el-button
                        v-if="lastRequest && !running"
                        link
                        type="primary"
                        @click="trace = lastRequest">
                        执行链路
                    </el-button>
                    <el-button
                        v-if="result && canOperate(path, 'update')"
                        link
                        type="primary"
                        @click="addTest('')">
                        添加为测试用例
                    </el-button>
                </div>
                <details v-if="recent.length">
                    <summary>最近运行 · 当前编辑器</summary>
                    <el-button
                        v-for="(r, i) in recent"
                        :key="r.id"
                        :disabled="running || committing"
                        class="ont-jump"
                        text
                        @click="restore(r)">
                        第 {{ count - i }} 次 · {{ r.at }}
                    </el-button>
                </details>
            </div>
            <footer>
                <el-button
                    v-if="running"
                    @click="cancel">
                    停止等待
                </el-button>
                <el-button
                    v-else-if="permitted"
                    type="primary"
                    :disabled="disabled || committing || !!problem"
                    @click="review = true">
                    <template #icon><ont-icon name="lucide:play" /></template>
                    {{ release ? '运行发布版' : '试跑当前配置' }}
                </el-button>
                <small v-else>此版本仅可查看</small>
            </footer>
        </template>
    </section>
    <logic-history
        v-if="history"
        :id="id"
        @close="history = false" />
    <trace-dialog
        v-if="trace"
        :agent-id="id"
        :request-id="trace"
        logic
        @close="trace = ''" />
    <ont-management-dialog
        v-if="confirming && result?.edits?.length"
        title="提交本体编辑"
        :description="
            draft.name +
            ' · V' +
            release +
            ' · 以下变更将正式写入本体，请逐项核对。'
        "
        :busy="committing"
        :save-disabled="!canCommit"
        save-text="确认写入本体"
        @close="confirming = false"
        @save="commit">
        <edit-summary :edits="result.edits" />
    </ont-management-dialog>
    <ont-management-dialog
        v-if="review"
        title="核对本次运行"
        :description="
            release
                ? '使用发布版 V' + release
                : '使用当前配置，包含尚未保存的更改。'
        "
        save-text="确认运行"
        :save-disabled="disabled || !!problem || !permitted"
        @close="review = false"
        @save="executeLogicFunction">
        <p v-if="draft.blocks.some(external)">
            模型接收指令和下列绑定变量。助手还会使用已配置的指令、资料、可见状态与只读工具。所有步骤依次执行，条件选择不会跳过调用。
        </p>
        <p v-else>本次执行不调用模型或助手。</p>
        <el-alert
            v-if="hasActions"
            type="info"
            :closable="false"
            title="在隔离场景中预览动作，后续助手、函数和对象查询共享本次模拟快照。确认运行不会写入正式本体。" />
        <p
            v-for="name in draft.inputs"
            :key="name">
            {{ name }} · {{ values.get(name) || '（空文本）' }}
        </p>
        <article
            v-for="b in draft.blocks"
            :key="b.name">
            <strong>{{ b.name }} · {{ kinds[b.kind] }}</strong>
            <p v-if="b.resourceId">
                {{ resources.get(b.name)?.title || b.model || b.resourceId }} ·
                V{{ b.version }}
            </p>
            <pre v-if="b.prompt">{{ b.prompt }}</pre>
            <p
                v-for="(value, key) in b.bindings"
                :key="key">
                {{ key }} ← {{ value }}
            </p>
            <p
                v-for="(set, key) in b.sets"
                :key="'set-' + key">
                {{ key }} ←
                {{ resources.get(b.name)?.setNames.get(key) || '已选对象集合' }}
                · V{{ set.version }}
            </p>
        </article>
        <small>
            最终输出 · {{ draft.output }} · {{ outputs[draft.outputType] }}
        </small>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref, computed, watch, shallowRef, onScopeDispose } from 'vue'
import {
    ElSegmented,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElAlert,
} from 'element-plus'
import { OntManagementDialog, OntIcon, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    commitEdits,
    execute,
    kinds,
    outputs,
    path,
    type Definition,
    type Edit,
    type Result,
} from './api'
import LogicHistory from './logic-history.vue'
import EditSummary from './edit-summary.vue'
import LogicEvals from './logic-evals.vue'
import TraceDialog from '../studio/trace-dialog.vue'
import type { Seed } from './eval-api'
import { external, type ResourceStatus } from './rules'
const props = defineProps<{
    id: string
    draft: Definition
    release: number
    published: number
    historical: boolean
    disabled: boolean
    problem: string
    resources: Map<string, ResourceStatus>
}>()
const emit = defineEmits<{
    running: [value: boolean]
    locate: [name: string]
    complete: []
    panel: []
    evalDirty: [value: boolean]
    evalBusy: [value: boolean]
}>()
const { canOperate, can } = usePermissions()
const permitted = computed(
    () =>
        canOperate(path, 'execute') &&
        (props.release > 0 || (!props.historical && canOperate(path, 'update')))
)
type Recent = {
    id: string
    result: Result
    inputs: Map<string, string>
    at: string
}
const result = shallowRef<Result>(),
    recent = shallowRef<Recent[]>([]),
    count = ref(0),
    values = ref(new Map<string, string>())
const hasActions = computed(() =>
    props.draft.blocks.some((b) => b.kind === 'ACTION')
)
const confirming = ref(false),
    committing = ref(false),
    committed = shallowRef<Edit[]>([]),
    token = ref('')
const canCommit = computed(
    () =>
        permitted.value &&
        props.release > 0 &&
        !!token.value &&
        result.value?.requestId === lastRequest.value &&
        !!result.value.edits?.length &&
        !props.disabled &&
        !props.problem &&
        can('object:action:execute')
)
// 一次性凭证只留在当前预览，不进入最近运行列表。
function resetCommit() {
    confirming.value = false
    committed.value = []
    token.value = ''
}
async function commit() {
    if (!confirming.value || !canCommit.value || committing.value) return
    committing.value = true
    emit('running', true)
    error.value = ''
    try {
        committed.value = await commitEdits(props.id, {
            requestId: lastRequest.value,
            release: props.release,
            commitToken: token.value,
            confirmed: true,
        })
    } catch (e) {
        error.value = failureMessage(e) + ' 请先核对动作记录和当前对象状态。'
    } finally {
        token.value = ''
        confirming.value = false
        committing.value = false
        emit('running', false)
    }
}
const evaluating = ref(false)
function setEvalBusy(value: boolean) {
    evaluating.value = value
    emit('evalBusy', value)
}
const mode = ref('预览'),
    history = ref(false),
    trace = ref(''),
    lastRequest = ref(''),
    seed = shallowRef<Seed>()
function addTest(block: string) {
    mode.value = '评估'
    emit('panel')
    if (!props.published) return
    const output = block
        ? result.value?.steps.find((step) => step.name === block)?.value
        : result.value?.value
    seed.value = {
        block,
        // 本体编辑包含可见属性快照，不能将整份快照自动写进测试集。
        expected:
            !block && props.draft.outputType === 'EDITS' ? '' : (output ?? ''),
        inputs: Object.fromEntries(
            props.draft.inputs.map((k) => [k, values.value.get(k) ?? ''])
        ),
    }
}
const review = ref(false),
    running = ref(false),
    error = ref(''),
    expanded = ref(true)
let active: AbortController | undefined
function input(name: string, value: string) {
    resetCommit()
    values.value.set(name, value)
    lastRequest.value = ''
    result.value = undefined
    error.value = ''
}
function restore(item: Recent) {
    resetCommit()
    values.value = new Map(item.inputs)
    result.value = item.result
    lastRequest.value = item.id
    error.value = ''
}
function clear() {
    resetCommit()
    values.value.clear()
    lastRequest.value = ''
    result.value = undefined
    error.value = ''
    recent.value = []
    count.value = 0
}
function renamed(old: string, name: string) {
    const value = values.value.get(old)
    if (value !== undefined) values.value.set(name, value)
}
function cancel() {
    active?.abort()
    error.value = '已停止等待，服务端可能仍在执行。'
}
async function executeLogicFunction() {
    if (
        running.value ||
        committing.value ||
        props.disabled ||
        !review.value ||
        !permitted.value ||
        props.problem
    )
        return
    review.value = false
    resetCommit()
    error.value = ''
    lastRequest.value = ''
    result.value = undefined
    const controller = (active = new AbortController())
    const inputs = Object.fromEntries(
        props.draft.inputs.map((k) => [k, values.value.get(k) ?? ''])
    )
    running.value = true
    emit('running', true)
    try {
        lastRequest.value = crypto.randomUUID()
        const next = await execute(
            props.id,
            {
                requestId: lastRequest.value,
                release: props.release,
                ...(props.release ? {} : { definition: props.draft }),
                ...(props.release && hasActions.value
                    ? { prepareCommit: true }
                    : {}),
                inputs,
                confirmed: true,
            },
            controller.signal
        )
        if (controller.signal.aborted) return
        if (
            props.release &&
            hasActions.value &&
            next.requestId === lastRequest.value
        )
            token.value = next.commitToken ?? ''
        delete next.commitToken
        result.value = next
        recent.value = [
            {
                id: lastRequest.value,
                result: next,
                inputs: new Map(values.value),
                at: new Date().toLocaleTimeString('zh-CN', { hour12: false }),
            },
            ...recent.value,
        ].slice(0, 5)
        count.value++
        emit('complete')
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        running.value = false
        emit('running', false)
    }
}
watch(
    () => props.draft,
    () => {
        review.value = false
        resetCommit()
        active?.abort()
        lastRequest.value = ''
        result.value = undefined
        error.value = ''
        recent.value = []
        count.value = 0
        for (const name of values.value.keys())
            if (!props.draft.inputs.includes(name)) values.value.delete(name)
    },
    { deep: true }
)
onScopeDispose(() => active?.abort())
defineExpose({ renamed, addTest })
</script>
<style scoped>
.ont-mode,
.ont-output-actions {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
}
.ont-output-actions {
    margin: 8px 0;
}
.ont-hint {
    padding: 12px;
}
.ont-debugger,
.ont-run-panel {
    display: flex;
    flex-direction: column;
    min-height: 0;
    min-width: 0;
    border-left: 1px solid var(--el-border-color);
}
header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    min-height: 42px;
    padding: 0 12px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-scroll {
    overflow: auto;
    flex: 1;
    padding: 12px;
}
.ont-jump {
    margin: 4px 0;
    width: 100%;
    white-space: normal;
    overflow-wrap: anywhere;
    height: auto;
    line-height: 1.5;
    justify-content: start;
}
h4 {
    margin: 8px 0 12px;
}
small,
p {
    line-height: 1.6;
    overflow-wrap: anywhere;
    color: var(--el-text-color-secondary);
}
p {
    margin-top: 0;
}
details,
article {
    border: 1px solid var(--el-border-color-light);
    border-radius: 5px;
    margin: 12px 0;
    padding: 10px;
    overflow-wrap: anywhere;
}
summary {
    cursor: pointer;
    font-weight: 600;
    line-height: 1.8;
}
pre {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    padding: 10px;
    background: var(--el-fill-color-light);
    line-height: 1.5;
}
.ont-output {
    max-height: 16rem;
    overflow: auto;
    border: 1px solid var(--el-color-primary-light-7);
    background: var(--el-color-primary-light-9);
}
footer {
    padding: 12px;
    border-top: 1px solid var(--el-border-color-light);
}
footer .el-button {
    width: 100%;
}
</style>
