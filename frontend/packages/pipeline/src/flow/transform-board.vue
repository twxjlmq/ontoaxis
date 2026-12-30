<template>
    <section
        class="ont-transform"
        :aria-label="split ? '拆分配置' : '转换配置'">
        <node-board-header
            v-model="label"
            :kind="rule.kind"
            :editable
            :applying
            :disabled="!canReadSource || previewing"
            :maxlength="512"
            @cancel="emit('cancel')"
            @apply="handleTransformAction('apply')">
            <el-select
                :options="inputs"
                v-model="input"
                aria-label="上游节点"
                placeholder="选择上游节点"
                filterable
                :disabled="blocked" />
            <template #actions>
                <el-button
                    v-if="!split"
                    :type="showCode ? 'primary' : 'default'"
                    aria-label="伪代码"
                    :aria-pressed="showCode"
                    plain
                    @click="toggleView('code')">
                    <ont-icon name="lucide:code-xml" />
                </el-button>
                <el-button
                    :type="showParameters ? 'primary' : 'default'"
                    plain
                    @click="toggleView('parameters')">
                    <template #icon>
                        <ont-icon name="lucide:sliders-horizontal" />
                    </template>
                    参数 {{ parameters.length }}
                </el-button>
            </template>
        </node-board-header>
        <preview-splitter
            :expanded="expanded"
            :visible="canReadSource">
            <div
                class="ont-board"
                :class="{ 'ont-browse': browsing }">
                <transform-picker
                    v-if="browsing"
                    :disabled="blocked || steps.length >= 32"
                    @add="add" />
                <main>
                    <div
                        v-if="!split && !view"
                        class="ont-path">
                        <el-button
                            v-for="(item, index) in steps"
                            :key="item.id"
                            :type="index === active ? 'primary' : 'default'"
                            plain
                            @click="active = index">
                            <template #icon>
                                <ont-icon :name="stepIcon(item.step.kind)" />
                            </template>
                            {{ index + 1 }} · {{ stepName(item.step) }}
                        </el-button>
                        <span v-if="steps.length >= 32">最多 32 步</span>
                    </div>
                    <el-form
                        label-position="top"
                        :disabled="blocked"
                        @submit.prevent>
                        <transform-parameters
                            v-if="showParameters"
                            v-model="parameters"
                            :others="others" />
                        <transform-pseudocode
                            v-else-if="showCode"
                            :steps="displaySteps" />
                        <template v-else>
                            <flow-load-error
                                v-if="columnError"
                                type="warning"
                                :message="columnError"
                                @retry="loadColumns" />
                            <el-card
                                v-if="current"
                                :key="current.id"
                                shadow="never">
                                <template #header>
                                    <div class="ont-heading">
                                        <strong>
                                            {{
                                                split
                                                    ? '拆分条件'
                                                    : stepName(current.step)
                                            }}
                                        </strong>
                                        <span v-if="loading">正在读取列…</span>
                                        <span v-else>
                                            {{ columns.length }} 列
                                        </span>
                                        <div
                                            v-if="editable && !split"
                                            class="ont-command">
                                            <el-button
                                                text
                                                aria-label="上一步"
                                                :disabled="!active"
                                                @click="move(-1)">
                                                <ont-icon
                                                    name="lucide:arrow-left" />
                                            </el-button>
                                            <el-button
                                                text
                                                aria-label="下一步"
                                                :disabled="
                                                    active === steps.length - 1
                                                "
                                                @click="move(1)">
                                                <ont-icon
                                                    name="lucide:arrow-right" />
                                            </el-button>
                                            <el-button
                                                text
                                                aria-label="复制步骤"
                                                :disabled="steps.length >= 32"
                                                @click="
                                                    add({ ...current.step })
                                                ">
                                                <ont-icon name="lucide:copy" />
                                            </el-button>
                                            <el-button
                                                text
                                                type="danger"
                                                aria-label="删除步骤"
                                                @click="remove">
                                                <ont-icon name="lucide:trash" />
                                            </el-button>
                                        </div>
                                    </div>
                                </template>
                                <transform-step
                                    v-model="current.step"
                                    :columns
                                    :parameters="parameterOptions"
                                    :paths
                                    :references
                                    :continuation="start < active" />
                            </el-card>
                            <el-empty
                                v-else
                                description="选择一种转换或函数开始配置" />
                        </template>
                    </el-form>
                </main>
            </div>
            <template #preview>
                <node-preview
                    v-model:expanded="expanded"
                    :title="label || (split ? '拆分' : '转换')"
                    :result
                    :executed
                    :can-run="canExecute"
                    :busy="applying"
                    :loading="previewing"
                    @run="handleTransformAction($event ? 'preview' : 'inspect')"
                    @cancel="cancelPreview">
                    <el-select
                        v-if="split"
                        v-model="branch"
                        class="ont-branch"
                        :disabled="applying"
                        filterable
                        aria-label="拆分结果">
                        <el-option
                            value="true"
                            label="True · 满足条件" />
                        <el-option
                            value="false"
                            label="False · 其余行" />
                    </el-select>
                </node-preview>
            </template>
        </preview-splitter>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-text
            v-if="!canReadSource"
            type="info">
            缺少来源查看权限
        </el-text>
    </section>
</template>
<script lang="ts" setup>
import { computed, ref, shallowRef, watch } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElCard,
    ElText,
    ElAlert,
    ElForm,
    ElEmpty,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { previewRules, type Rule } from './api'
import { useFlowRequest } from './use-flow-request'
import FlowLoadError from './flow-load-error.vue'
import type { PreviewAction } from './use-node-preview'
import {
    useNodeBoard,
    type NodeBoardProps,
    type NodeBoardEmits,
} from './use-node-board'
import NodeBoardHeader from './node-board-header.vue'
import { inputOptions, port, formatIssue, replaceRule } from './rules'
import {
    stepName,
    stepIcon,
    createStep,
    type Step,
    type Expression,
    type Option,
} from './transform-functions'
import NodePreview from './node-preview.vue'
import PreviewSplitter from './preview-splitter.vue'
import TransformPseudocode from './transform-pseudocode.vue'
import TransformStep from './transform-step.vue'
import TransformPicker from './transform-picker.vue'
import TransformParameters from './transform-parameters.vue'

const props = defineProps<NodeBoardProps>()
const emit = defineEmits<NodeBoardEmits>()
const {
    result,
    executed,
    applying,
    previewing,
    error,
    runBoard,
    cancelPreview,
    clearPreview,
    blocked,
} = useNodeBoard(props, (rule) => emit('apply', rule))
const split = props.rule.kind === 'SPLIT'
const inputs = computed(() => inputOptions(props.nodes, props.rule))
const input = ref(props.rule.inputs[0] ?? '')
const label = ref(props.rule.label ?? '')
const parameters = ref([...(props.rule.parameters ?? [])])
type AuxiliaryView = 'code' | 'parameters'
const view = ref<AuxiliaryView>()
const showCode = computed(() => view.value === 'code')
const showParameters = computed(() => view.value === 'parameters')
const browsing = computed(() => props.editable && !split && !view.value)
function toggleView(next: AuxiliaryView) {
    view.value = view.value === next ? undefined : next
}
const others = computed(() =>
    props.nodes.flatMap((node) =>
        node.id === props.rule.id ? [] : (node.parameters ?? [])
    )
)
const parameterOptions = computed(() =>
    [...parameters.value, ...others.value]
        .filter((item) => item.name)
        .map((item) => ({
            label: item.name + ' · ' + item.type,
            value: item.name,
        }))
)
const paths = computed(() =>
    props.nodes.flatMap((node, i) =>
        node.kind === 'TRANSFORM' &&
        node.id !== props.rule.id &&
        node.steps?.length
            ? [
                  {
                      value: node.id,
                      label: i + 1 + ' · ' + (node.label || '转换'),
                  },
              ]
            : []
    )
)
const references = computed(() =>
    paths.value.flatMap((path) => {
        const defined =
            props.nodes
                .find((node) => node.id === path.value)
                ?.steps?.filter((s) => s.kind === 'DERIVE' && s.target) ?? []
        return defined
            .filter(
                (s) =>
                    defined.filter((other) => other.target === s.target)
                        .length === 1
            )
            .map((s) => ({
                label: path.label + ' / ' + s.target,
                value: path.value + ':' + s.target,
            }))
    })
)

// 仅在点击应用并通过服务端结构检查后提交整个路径。稳定键用于步骤调整顺序和切换表单。
let sequence = 0
const steps = ref(
    (props.rule.steps ?? []).map((step) => ({
        id: ++sequence,
        step,
    }))
)
const active = ref(0)
const current = computed(() => steps.value[active.value])
if (split && !steps.value.length) add(createStep('FILTER'))
function add(step: Step) {
    steps.value.push({ id: ++sequence, step })
    active.value = steps.value.length - 1
}
function preserveGroupKeys() {
    draft().steps?.forEach((step, i) => {
        steps.value[i].step = step
    })
}
function remove() {
    preserveGroupKeys()
    steps.value.splice(active.value, 1)
    active.value = Math.max(0, Math.min(active.value, steps.value.length - 1))
}
function move(delta: number) {
    preserveGroupKeys()
    const [item] = steps.value.splice(active.value, 1)
    active.value += delta
    steps.value.splice(active.value, 0, item)
}
// 同一组透视值或指标共用输入结构和分组列。
const start = computed(() => {
    let i = active.value
    const kind = current.value?.step.kind
    if (kind === 'AGGREGATE' || kind === 'PIVOT') {
        while (i > 0 && steps.value[i - 1].step.kind === kind) i--
    }
    return i
})
function draft(count = steps.value.length): Rule {
    let previous: Step | undefined
    const configured = steps.value.slice(0, count).map(({ step }) => {
        if (
            previous?.kind === step.kind &&
            ['AGGREGATE', 'PIVOT'].includes(step.kind)
        ) {
            return {
                ...step,
                fields: previous.fields,
                field: step.kind === 'PIVOT' ? previous.field : step.field,
            }
        }
        previous = step
        return step
    })
    return {
        ...props.rule,
        label: label.value,
        inputs: input.value ? [input.value] : [],
        steps: configured,
        parameters: parameters.value,
    }
}
// 伪代码只显示可识别的路径名称，执行和保存仍使用原始标识。
function displayExpression(expression?: Expression): Expression | undefined {
    if (!expression) return
    if (expression.op === 'REUSE') {
        return {
            op: 'REUSE',
            value:
                references.value.find((item) => item.value === expression.value)
                    ?.label ?? '引用已失效',
        }
    }
    if (!expression.args) return expression
    return {
        ...expression,
        args: expression.args.map((arg) => displayExpression(arg) ?? arg),
    }
}
const displaySteps = computed(() =>
    draft().steps?.map((step) => ({
        ...step,
        field:
            step.kind === 'REUSE'
                ? (paths.value.find((item) => item.value === step.field)
                      ?.label ?? '引用已失效')
                : step.field,
        expression: displayExpression(step.expression),
    }))
)

const columns = shallowRef<Option[]>([])
const {
    loading,
    error: columnError,
    requestLatest: readColumns,
    cancel: cancelColumns,
} = useFlowRequest()
async function loadColumns() {
    columns.value = []
    if (!props.canReadSource || !input.value) return cancelColumns()
    const prefix = start.value
    const graph = replaceRule(props.nodes, draft(prefix))
    const target = prefix ? props.rule.id : input.value
    const data = await readColumns((signal) =>
        previewRules(graph, target, false, signal)
    )
    if (!data) return
    if (!data.fields.length)
        columnError.value =
            data.issues
                .map((issue) => formatIssue(props.nodes, issue))
                .join(' · ') || '请检查上游节点与之前步骤。'
    columns.value = data.fields.map((f) => ({
        label: f.name,
        value: f.name,
        type: f.type,
    }))
}
watch(
    [
        () => props.canReadSource,
        input,
        () => current.value?.id,
        start,
        showParameters,
    ],
    () => {
        if (!showParameters.value || !props.canReadSource) loadColumns()
    },
    { immediate: true }
)

const branch = ref('true')
const expanded = ref(true)
watch([input, label, branch, steps, parameters], clearPreview, { deep: true })
function handleTransformAction(action: PreviewAction) {
    error.value = ''
    if (!input.value || !steps.value.length) {
        error.value = '请选择上游节点并配置转换步骤。'
        return
    }
    const configured = draft()
    const names = new Set(others.value.map((item) => item.name))
    for (const parameter of parameters.value) {
        if (
            names.has(parameter.name) ||
            !/^[\p{L}\p{N}_]{1,64}$/u.test(parameter.name)
        ) {
            error.value = '参数名必须唯一，仅允许文字、数字和下划线。'
            view.value = 'parameters'
            return
        }
        names.add(parameter.name)
    }
    void runBoard(action, configured, port(configured, branch.value))
}
</script>
<style scoped src="./transform-board.css"></style>
