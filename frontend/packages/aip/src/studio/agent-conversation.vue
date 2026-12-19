<template>
    <section class="ont-preview">
        <header>
            <el-button
                text
                aria-label="清空对话"
                title="清空对话"
                :disabled="pending"
                @click="reset">
                <ont-icon name="lucide:refresh-cw" />
            </el-button>
            <span>
                {{
                    asFunction
                        ? '函数试用 · V' + release
                        : release
                          ? '正式对话 · V' + release
                          : '试聊 · 使用当前配置'
                }}
            </span>
            <el-button
                v-if="release && !embedded && !asFunction"
                text
                :disabled="pending"
                @click="history = true">
                历史会话
            </el-button>
            <el-button
                text
                :disabled="pending"
                @click="options = true">
                运行设置
            </el-button>
        </header>
        <div
            ref="thread"
            class="ont-dialogue"
            aria-live="polite">
            <div
                v-if="!turns.length && !active"
                class="ont-intro">
                <span>{{ definition.avatar }}</span>
                <strong>{{ definition.name }}</strong>
                <p>{{ definition.description }}</p>
            </div>
            <article
                v-for="turn in turns"
                :key="turn.result.requestId">
                <p class="ont-question">{{ turn.question }}</p>
                <details v-if="turn.result.steps.length">
                    <summary>执行步骤 · {{ turn.result.steps.length }}</summary>
                    <p
                        v-for="(s, i) in turn.result.steps"
                        :key="turn.result.requestId + '-' + i">
                        {{ s.name }} · {{ s.kind }} · {{ s.elapsedMs }} ms
                    </p>
                </details>
                <el-button
                    v-if="!embedded && turn.result.requestId"
                    link
                    type="primary"
                    @click="traceId = turn.result.requestId">
                    查看执行链路
                </el-button>
                <p>{{ turn.result.answer }}</p>
                <object-citations
                    v-if="turn.result.objectCitations.length"
                    :rows="turn.result.objectCitations"
                    @select="selectCitation" />
                <el-button
                    v-for="(r, idx) in turn.result.references"
                    :key="r.id"
                    link
                    type="primary"
                    @click="
                        emit(
                            'citation',
                            r.id,
                            r.release,
                            pageAt(turn.result, idx)
                        )
                    ">
                    {{ titles[r.id] || '查看知识' }} · V{{ r.release }}
                    <span v-if="pageAt(turn.result, idx)">
                        · PDF 第 {{ pageAt(turn.result, idx) }} 页
                    </span>
                </el-button>
                <div
                    v-if="turn.result.actionId"
                    class="ont-suggestion">
                    <strong>
                        动作建议 · {{ turn.action }} V{{
                            turn.result.actionVersion
                        }}
                    </strong>
                    <p
                        v-for="(value, key) in turn.result.parameters"
                        :key="key">
                        {{ key }} = {{ value }}
                    </p>
                    <el-button
                        v-if="release && canTransfer"
                        :disabled="disabled || pending"
                        @click="handoff(turn)">
                        在智能助手中核对
                    </el-button>
                    <small v-else>仅展示建议，不执行动作。</small>
                </div>
                <div v-if="release && !asFunction">
                    <el-button
                        text
                        :bg="turn.helpful === true"
                        :disabled="disabled || pending"
                        @click="rate(turn, true)">
                        有用
                    </el-button>
                    <el-button
                        text
                        :bg="turn.helpful === false"
                        :disabled="disabled || pending"
                        @click="rate(turn, false)">
                        无用
                    </el-button>
                    <el-button
                        text
                        :disabled="pending"
                        @click="prefill(turn.question)">
                        重新提问
                    </el-button>
                </div>
            </article>
            <article v-if="active">
                <p class="ont-question">{{ question }}</p>
                <p>{{ partial || '正在处理本轮问题…' }}</p>
            </article>
            <div
                v-if="!active && !turns.length && prompts.length"
                class="ont-prompts">
                <small>你可以问我</small>
                <el-button
                    v-for="prompt in prompts"
                    :key="prompt"
                    @click="prefill(prompt)">
                    <ont-icon
                        class="ont-quote"
                        name="lucide:quote" />
                    {{ prompt }}
                </el-button>
            </div>
        </div>
        <footer>
            <div
                v-if="changed.length"
                class="ont-state"
                role="status">
                <span
                    v-for="v in changed"
                    :key="v.name">
                    {{ v.name }} · 已选 {{ objectSets[v.name]?.length }} 个对象
                </span>
            </div>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                @close="error = ''" />
            <el-button
                v-if="!embedded && error && failedRequest"
                type="primary"
                link
                @click="traceId = failedRequest">
                查看失败链路
            </el-button>
            <trace-dialog
                v-if="traceId"
                :agent-id="id"
                :request-id="traceId"
                @close="traceId = ''" />
            <small v-if="disabled">
                仅在可运行的工作稿或发布版中使用，需有效模型、完整配置和运行权限。
            </small>
            <div class="ont-input">
                <el-input
                    ref="composer"
                    v-model="question"
                    aria-label="当前问题"
                    type="textarea"
                    resize="none"
                    :rows="2"
                    maxlength="2000"
                    :placeholder="
                        definition.placeholder ||
                        '输入问题，按 Ctrl + Enter 发送'
                    "
                    :disabled="pending"
                    @keydown.ctrl.enter.prevent="review" />
                <el-button
                    v-if="active"
                    @click="cancel">
                    停止等待
                </el-button>
                <el-button
                    v-else
                    type="primary"
                    :disabled="disabled || pending || !question.trim()"
                    @click="review">
                    发送
                </el-button>
            </div>
        </footer>
        <session-history
            v-if="history"
            :id="id"
            :release="release"
            @close="history = false"
            @resume="resume"
            @forgot="forgot" />
        <ont-management-dialog
            v-if="options"
            title="运行设置"
            @close="options = false">
            <el-form
                label-position="top"
                @submit.prevent>
                <el-checkbox
                    v-if="!asFunction"
                    v-model="streaming">
                    流式回答
                </el-checkbox>
                <p v-if="streaming">
                    有引用、工具或历史问答时，系统可能在复核权限后一次性展示完整回答。
                </p>
                <el-checkbox v-model="native">使用模型原生工具调用</el-checkbox>
                <p>
                    默认使用结构化指令。请确认所选模型支持原生工具协议后再启用。
                </p>
                <el-checkbox v-model="includeHistory">
                    附带最近三轮问答
                </el-checkbox>
                <el-form-item
                    v-for="v in mapped"
                    :key="v.name"
                    :label="v.name + ' · 集合状态'">
                    <span>{{ describeSet(v) }}</span>
                    <el-button
                        link
                        type="primary"
                        :disabled="pending"
                        @click="writeSet(v, [])">
                        设为空集合
                    </el-button>
                    <el-button
                        link
                        type="primary"
                        :disabled="pending || !(v.name in objectSets)"
                        @click="restoreSet(v)">
                        恢复初始集合
                    </el-button>
                </el-form-item>
                <el-form-item
                    v-for="v in strings"
                    :key="v.name"
                    :label="v.name + ' · ' + (v.visible ? '模型可见' : '隐藏')">
                    <el-input
                        v-model="values[v.name]"
                        type="textarea"
                        maxlength="2000"
                        placeholder="输入本次会话的变量值" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="options = false">完成</el-button>
            </template>
        </ont-management-dialog>
        <ont-management-dialog
            v-if="request"
            :title="asFunction ? '核对函数调用范围' : '核对本轮发送范围'"
            :save-text="asFunction ? '确认调用' : '确认发送'"
            :save-disabled="disabled"
            @close="request = undefined"
            @save="send">
            <p>
                将向 {{ definition.model }} 发送系统指令、本轮问题和
                {{ request.history.length }} 轮历史问答。
            </p>
            <p>{{ request.question }}</p>
            <template
                v-if="
                    release &&
                    !asFunction &&
                    !embedded &&
                    !definition.variables.length &&
                    !definition.tools.length
                ">
                <el-checkbox v-model="retain">保留本轮问答正文</el-checkbox>
                <p>
                    仅保留本轮本人问题和答复，不保存上文或工具内容。可在历史会话中清除正文。
                </p>
            </template>
            <p>
                知识依据
                {{ definition.references.length }}
                条，每条发送标题及与问题相关的一个片段（最多 1500
                字），模型可见变量和集合检索结果包括 {{ visible || '无' }}。
            </p>
            <p v-if="tools">
                已授权工具为
                {{ tools }}。只读查询和函数结果可发送给模型，动作只生成建议。
            </p>
            <object-fields
                v-if="objectSources.length"
                v-model="fields"
                :sources="objectSources" />
            <details>
                <summary>查看内容和版本</summary>
                <p>{{ definition.instructions }}</p>
                <p
                    v-for="v in definition.variables.filter((x) => x.visible)"
                    :key="v.name">
                    {{ v.name }} ·
                    {{ v.kind === 'STRING' ? values[v.name] : describeSet(v) }}
                </p>
                <p
                    v-for="r in definition.references"
                    :key="r.id">
                    {{ titles[r.id] || r.id }} · V{{ r.release }}
                </p>
                <div
                    v-for="(t, i) in request.history"
                    :key="i">
                    <p>{{ t.question }}</p>
                    <p>{{ t.answer }}</p>
                </div>
            </details>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, watch, shallowRef, nextTick, onScopeDispose } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElCheckbox,
    ElButton,
    ElInput,
} from 'element-plus'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { type Definition } from './api'
import ObjectFields from './object-fields.vue'
import ObjectCitations from './object-citations.vue'
import SessionHistory from './session-history.vue'
import type { Restored } from './sessions'
import {
    feedback,
    runAgent,
    transfer,
    type Request,
    type Answer,
    type Handoff,
} from './run-api'
import TraceDialog from './trace-dialog.vue'
import { path as chatPath } from '../chat/api'
const props = defineProps<{
    id: string
    release: number
    titles: Record<string, string>
    definition: Definition
    disabled: boolean
    embedded?: boolean
    origin?: Request['origin']
    asFunction?: boolean
}>()
function pageAt(
    result: { steps: Array<{ kind: string; page?: number }> },
    index: number
) {
    const page = result.steps.filter((step) => step.kind === 'WIKI')[index]
        ?.page
    return page && page > 0 ? page : undefined
}
const emit = defineEmits<{
    citation: [id: string, release: number, page?: number]
    handoff: [data: Handoff]
    answer: [value: string]
    setChange: [name: string, typeId: string, ids: string[]]
    running: [busy: boolean]
}>()
type Turn = {
    question: string
    result: Answer
    action: string
    helpful?: boolean
}
const { can, canOperate } = usePermissions()
const canTransfer = computed(
    () =>
        !props.embedded &&
        !props.asFunction &&
        canOperate(chatPath, 'create') &&
        canOperate(chatPath, 'execute') &&
        [
            'aip:chat:read',
            'object:action:read',
            'object:action:execute',
            'object:type:read',
            'object:instance:read',
            'object:link:read',
        ].every((p) => can(p))
)
const turns = ref<Turn[]>([]),
    request = shallowRef<Request>(),
    active = shallowRef<AbortController>()
const composer = ref<InstanceType<typeof ElInput>>(),
    thread = ref<HTMLElement>()
const values = ref<Record<string, string>>({})
const objectSets = ref<NonNullable<Request['objectSets']>>(Object.create(null))
const mapped = computed(() =>
    props.definition.variables.filter(
        (v) => v.kind === 'OBJECT_SET' && (v.outputFrom || v.citationFrom)
    )
)
const changed = computed(() =>
    mapped.value.filter((v) => v.name in objectSets.value)
)
function describeSet(v: Definition['variables'][number]) {
    return v.name in objectSets.value
        ? '已选 ' +
              objectSets.value[v.name].length +
              ' 个对象，与固定集合取交集'
        : '初始集合 · V' + v.setVersion
}
function writeSet(v: Definition['variables'][number], ids: string[]) {
    objectSets.value[v.name] = ids
    emit('setChange', v.name, v.objectTypeId, ids)
}
function restoreSet(v: Definition['variables'][number]) {
    delete objectSets.value[v.name]
    // 助手下轮恢复固定范围，宿主不再持有上次答复的静态成员。
    emit('setChange', v.name, v.objectTypeId, [])
}
function selectCitation(row: Answer['objectCitations'][number]) {
    if (props.disabled || pending.value || request.value) return
    for (const v of mapped.value) {
        if (
            v.citationFrom === row.name &&
            row.targets?.includes(v.name) &&
            v.objectTypeId.toLowerCase() === row.typeId.toLowerCase()
        )
            writeSet(v, [row.id])
    }
}
const traceId = ref(''),
    failedRequest = ref('')
const error = ref(''),
    question = ref(''),
    options = ref(false),
    native = ref(false),
    streaming = ref(false),
    partial = ref(''),
    includeHistory = ref(true),
    pending = ref(false)
const strings = computed(() =>
    props.definition.variables.filter((v) => v.kind === 'STRING' && v.visible)
)
const prompts = computed(() => [
    ...new Set(props.definition.starters.filter((s) => s.trim())),
])
const visible = computed(() =>
    props.definition.variables
        .filter((v) => v.visible)
        .map((v) => v.name)
        .join('、')
)
const tools = computed(() =>
    props.definition.tools.map((t) => t.name).join('、')
)
let session: string = crypto.randomUUID()
const retain = ref(false),
    history = ref(false)
function resume(data: Restored) {
    reset()
    history.value = false
    session = data.sessionId
    includeHistory.value = false
    turns.value = data.turns.map((t) => ({
        question: t.question,
        action: '',
        helpful: t.helpful ?? undefined,
        result: {
            requestId: t.requestId,
            answer: t.answer,
            steps: [],
            references: props.definition.references,
            objectCitations: [],
            variables: {},
            actionId: '',
            actionVersion: 0,
            parameters: {},
        },
    }))
    void nextTick(() => {
        if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
    })
}
function forgot(id: string) {
    if (session === id) reset()
}
const fields = ref<Record<string, string[]>>({})
const objectSources = computed(() => [
    ...props.definition.variables
        .filter((v) => v.visible && v.kind === 'OBJECT_SET')
        .map((v) => ({ name: v.name, typeId: v.objectTypeId })),
    ...props.definition.tools
        .filter((t) => t.kind === 'OBJECT')
        .map((t) => ({ name: t.name, typeId: t.refId })),
])
function defaults() {
    for (const v of changed.value) emit('setChange', v.name, v.objectTypeId, [])
    objectSets.value = Object.create(null)
    values.value = Object.fromEntries(
        strings.value.map((v) => [v.name, v.value])
    )
}
function reset() {
    session = crypto.randomUUID()
    turns.value = []
    question.value = error.value = ''
    request.value = undefined
    defaults()
}
function prefill(prompt: string) {
    question.value = prompt
    composer.value?.focus()
}
function review() {
    if (props.disabled || pending.value || !question.value.trim()) return
    retain.value = false
    fields.value = {}
    request.value = {
        requestId: crypto.randomUUID(),
        origin: props.origin,
        sessionId: session,
        release: props.release,
        ...(!props.release ? { definition: props.definition } : {}),
        question: question.value.trim(),
        variables: { ...values.value },
        ...(changed.value.length
            ? { objectSets: { ...objectSets.value } }
            : {}),
        nativeTools: native.value,
        confirmed: true,
        history: includeHistory.value
            ? turns.value.slice(-3).map((t) => ({
                  question: t.question,
                  answer: t.result.answer.slice(0, 8192),
              }))
            : [],
    }
}
async function operate(work: () => Promise<void>) {
    if (pending.value || props.disabled) return
    pending.value = true
    failedRequest.value = ''
    error.value = ''
    try {
        await work()
    } catch (e) {
        if (!active.value?.signal.aborted) error.value = failureMessage(e)
    } finally {
        active.value = undefined
        pending.value = false
    }
}
function send() {
    const body = request.value
    if (!body) return
    request.value = undefined
    void operate(async () => {
        const controller = (active.value = new AbortController())
        partial.value = ''
        failedRequest.value = body.requestId
        const result = await runAgent(
            props.id,
            {
                ...body,
                ...(retain.value ? { keepHistory: true } : {}),
                ...(Object.keys(fields.value).length
                    ? { objectFields: fields.value }
                    : {}),
            },
            controller.signal,
            streaming.value
                ? (delta) => {
                      if (controller.signal.aborted) return
                      partial.value += delta
                      void nextTick(() => {
                          if (thread.value)
                              thread.value.scrollTop = thread.value.scrollHeight
                      })
                  }
                : undefined,
            props.asFunction
        )
        if (controller.signal.aborted) return
        failedRequest.value = ''
        const action =
            props.definition.tools.find(
                (t) =>
                    t.kind === 'ACTION' &&
                    t.refId === result.actionId &&
                    t.version === result.actionVersion
            )?.name || result.actionId
        turns.value.push({ question: body.question, result, action })
        for (const variable of mapped.value) {
            if (
                !variable.outputFrom ||
                !result.objectSets ||
                !Object.hasOwn(result.objectSets, variable.name)
            )
                continue
            writeSet(variable, result.objectSets[variable.name])
        }
        emit('answer', result.answer)
        const updatedValues = strings.value.map((variable) => {
            const { name } = variable
            const value =
                result.variables[name] ?? values.value[name] ?? variable.value
            return [name, value] as const
        })
        values.value = Object.fromEntries(updatedValues)
        question.value = ''
        await nextTick()
        if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
    })
}
function cancel() {
    active.value?.abort()
    error.value = '已停止等待。服务器可能仍在处理本轮请求。'
}
function rate(t: Turn, helpful: boolean) {
    void operate(async () => {
        await feedback(props.id, t.result.requestId, helpful)
        t.helpful = helpful
    })
}
async function handoff(t: Turn) {
    let data: Handoff | undefined
    await operate(async () => {
        const chat = await transfer(props.id, t.result.requestId)
        data = {
            chat,
            question: t.question,
            result: t.result,
            titles: props.titles,
        }
    })
    // 先结束转入请求，再由路由离开保护判断能否切换到核对表单。
    if (data) emit('handoff', data)
}
watch(pending, (v) => emit('running', v), { flush: 'sync' })
watch(
    () => props.definition,
    () => {
        request.value = undefined
        active.value?.abort()
    },
    { deep: true }
)
watch(() => JSON.stringify(props.definition.variables), defaults, {
    immediate: true,
})
watch(
    () =>
        JSON.stringify([
            props.id,
            props.release,
            props.definition.providerId,
            props.definition.providerVersion,
            props.definition.model,
            props.definition.references,
            props.definition.variables,
            props.definition.tools,
        ]),
    reset
)
onScopeDispose(() => active.value?.abort())
</script>
<style scoped>
.ont-preview,
.ont-dialogue,
.ont-intro,
.ont-prompts {
    display: flex;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
}
.ont-preview {
    margin: 14px;
    flex: 1;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    box-shadow: var(--el-box-shadow-lighter);
}
.ont-state {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    font-size: 12px;
    color: var(--el-color-primary);
    max-height: 68px;
    overflow: auto;
}
header,
.ont-input {
    display: flex;
    gap: 8px;
    align-items: center;
}
header {
    justify-content: space-between;
    padding: 8px;
    flex-wrap: wrap;
}
header span,
small,
summary {
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
.ont-dialogue,
footer {
    margin: 0 auto;
    width: min(92%, 760px);
}
.ont-dialogue {
    flex: 1;
    overflow: auto;
    gap: 20px;
}
.ont-intro {
    align-items: center;
    margin: auto;
    text-align: center;
    max-width: 460px;
    gap: 12px;
    flex-shrink: 0;
}
.ont-intro span {
    font-size: 34px;
}
.ont-intro strong {
    font-size: 18px;
}
.ont-prompts {
    gap: 8px;
    flex-shrink: 0;
}
.ont-prompts .el-button {
    justify-content: start;
    margin: 0;
    height: auto;
    padding: 12px;
    white-space: normal;
    overflow-wrap: anywhere;
    text-align: left;
    line-height: 1.5;
}
.ont-prompts .ont-quote {
    margin-right: 8px;
}
p,
.ont-suggestion {
    overflow-wrap: anywhere;
    line-height: 1.6;
    white-space: pre-wrap;
}
.ont-suggestion,
.ont-question {
    background: var(--el-fill-color-light);
    border-radius: 6px;
    padding: 12px;
}
.ont-question {
    width: fit-content;
    max-width: 88%;
    margin-left: auto;
}
footer {
    padding: 16px 0;
}
.ont-input {
    margin-top: 8px;
}
summary {
    cursor: pointer;
}
</style>
