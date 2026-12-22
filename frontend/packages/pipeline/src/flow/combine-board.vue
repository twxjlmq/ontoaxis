<template>
    <section
        class="ont-combine"
        :aria-label="join ? '配置关联' : '配置合并'">
        <node-board-header
            v-model="name"
            :kind="rule.kind"
            :editable="editable && canReadSource"
            :applying
            :disabled="!!problem(draft) || loading || !!error || previewing"
            :maxlength="512"
            @cancel="emit('cancel')"
            @apply="handleCombineAction('apply')" />
        <div class="ont-config">
            <el-form
                label-position="top"
                :disabled="blocked">
                <h4>输入</h4>
                <div
                    v-if="join"
                    class="ont-sides">
                    <template
                        v-for="(side, index) in sides"
                        :key="side.key">
                        <el-button
                            v-if="index"
                            text
                            aria-label="交换左右表"
                            :disabled="draft.inputs.length !== 2"
                            @click="swap">
                            <ont-icon name="lucide:arrow-left-right" />
                        </el-button>
                        <el-form-item
                            :label="side.label + '输入'"
                            required>
                            <el-select
                                :options="choices"
                                :model-value="draft.inputs[index]"
                                :aria-label="side.label + '输入'"
                                filterable
                                placeholder="选择输入"
                                :disabled="index === 1 && !draft.inputs[0]"
                                @change="setSide(index, $event)" />
                        </el-form-item>
                    </template>
                </div>
                <el-form-item
                    v-else
                    label="选择 2 至 4 个输入"
                    required>
                    <el-select
                        :options="choices"
                        :model-value="draft.inputs"
                        aria-label="合并输入"
                        multiple
                        :multiple-limit="4"
                        filterable
                        placeholder="选择上游节点"
                        @change="patch({ inputs: $event })" />
                </el-form-item>
                <p v-if="!join">
                    按第一个输入的列顺序合并所有行，保留重复行。所有输入的列名和类型必须一致。
                </p>
                <template v-else>
                    <el-form-item
                        label="关联方式"
                        required>
                        <el-select
                            :model-value="draft.operator"
                            aria-label="关联方式"
                            @change="patch({ operator: $event })">
                            <el-option
                                v-for="(label, op) in operators.JOIN"
                                :key="op"
                                :label="label"
                                :value="op" />
                        </el-select>
                    </el-form-item>
                    <h4>匹配条件</h4>
                    <div
                        v-for="(pair, index) in pairs"
                        :key="pairIds[index]"
                        class="ont-pair">
                        <template
                            v-for="(side, i) in sides"
                            :key="side.key">
                            <span v-if="i">=</span>
                            <el-select
                                :model-value="pair[side.key] || undefined"
                                :placeholder="side.label + '字段'"
                                filterable
                                :aria-label="side.label + '字段 ' + (index + 1)"
                                @change="setPair(index, side.key, $event)">
                                <field-options :fields="schemas[i] ?? []" />
                            </el-select>
                        </template>
                        <el-button
                            v-if="editable"
                            text
                            :aria-label="'移除条件 ' + (index + 1)"
                            :disabled="pairs.length === 1"
                            @click="removePair(index)">
                            <ont-icon name="lucide:x" />
                        </el-button>
                    </div>
                    <el-button
                        v-if="editable"
                        link
                        type="primary"
                        :disabled="pairs.length >= 10"
                        @click="addPair">
                        <template #icon>
                            <ont-icon name="lucide:plus" />
                        </template>
                        添加条件
                    </el-button>
                    <el-collapse>
                        <el-collapse-item
                            title="高级选项"
                            name="advanced">
                            <el-form-item label="右表字段前缀">
                                <el-input
                                    :model-value="draft.target"
                                    aria-label="右表字段前缀"
                                    maxlength="128"
                                    clearable
                                    placeholder="留空时不添加前缀"
                                    @update:model-value="
                                        patch({ target: $event })
                                    " />
                                <p class="ont-prefix-hint">
                                    留空时右表字段保持原名；若与左表同名列冲突，请填写前缀或调整输出列。
                                </p>
                            </el-form-item>
                            <el-form-item
                                v-for="(side, i) in sides"
                                :key="side.key"
                                :label="side.label + '输出列'">
                                <el-select
                                    :model-value="draft[side.columns] ?? []"
                                    :aria-label="side.label + '输出列'"
                                    multiple
                                    clearable
                                    filterable
                                    placeholder="默认全部列"
                                    @change="patch({ [side.columns]: $event })">
                                    <el-option
                                        v-for="column in schemas[i]"
                                        :key="column.name"
                                        :value="column.name" />
                                </el-select>
                            </el-form-item>
                        </el-collapse-item>
                    </el-collapse>
                </template>
            </el-form>
            <section class="ont-sample">
                <nav>
                    <el-button
                        v-for="(input, i) in draft.inputs"
                        :key="input + ':' + i"
                        text
                        :bg="target === input"
                        :disabled="applying"
                        @click="show(input)">
                        <template #icon>
                            <ont-icon name="lucide:table-2" />
                        </template>
                        {{ join ? sides[i].label : '输入 ' + (i + 1) }} ·
                        {{ schemas[i]?.length ?? 0 }} 列
                    </el-button>
                    <el-button
                        text
                        :bg="!target"
                        :disabled="applying"
                        @click="show('')">
                        <template #icon>
                            <ont-icon name="lucide:package-check" />
                        </template>
                        输出
                    </el-button>
                </nav>
                <el-alert
                    v-if="!canReadSource"
                    title="缺少来源查看权限，仅显示已保存的规则配置。"
                    type="info"
                    :closable="false" />
                <flow-load-error
                    v-else-if="error"
                    :message="error"
                    @retry="load" />
                <p v-else-if="loading">正在读取输入结构…</p>
                <template v-else>
                    <el-alert
                        v-if="failure"
                        type="error"
                        :title="failure"
                        :closable="false" />
                    <node-preview
                        :key="target"
                        v-model:expanded="expanded"
                        :class="{ 'ont-collapsed': !expanded }"
                        :title="previewTitle"
                        :result="result ?? inputViews[inputIndex]"
                        :executed
                        :can-run="canExecute"
                        :busy="applying"
                        :loading="previewing"
                        :disabled="!!previewProblem"
                        :disabled-text="previewProblem"
                        @run="
                            handleCombineAction($event ? 'preview' : 'inspect')
                        "
                        @cancel="cancelPreview" />
                    <div
                        v-if="!target && !join && schemas.length"
                        class="ont-union">
                        <h4>列对应关系</h4>
                        <ont-data-table
                            :data="columns"
                            row-key="name"
                            max-height="350">
                            <el-table-column
                                label="输出列"
                                prop="name"
                                min-width="120" />
                            <el-table-column
                                v-for="(input, i) in draft.inputs"
                                :key="input + ':' + i"
                                :label="'输入 ' + (i + 1)"
                                min-width="100">
                                <template #default="{ row }">
                                    <span
                                        :class="{
                                            'ont-mismatch':
                                                !row.types[i] ||
                                                row.types[i].toLowerCase() !==
                                                    row.types[0]?.toLowerCase(),
                                        }">
                                        {{ row.types[i] || '缺少列' }}
                                    </span>
                                </template>
                            </el-table-column>
                        </ont-data-table>
                    </div>
                </template>
            </section>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { computed, shallowRef, ref, watch } from 'vue'
import {
    ElInput,
    ElTableColumn,
    ElButton,
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
    ElCollapse,
    ElCollapseItem,
    ElAlert,
} from 'element-plus'
import { OntIcon, OntDataTable } from '@ontoaxis/ui'
import { previewRules, type Rule, type Preview } from './api'
import { inputOptions, joinKeys, operators, problem } from './rules'
import { useFlowRequest } from './use-flow-request'
import FlowLoadError from './flow-load-error.vue'
import FieldOptions from './field-options.vue'
import type { PreviewAction } from './use-node-preview'
import {
    useNodeBoard,
    type NodeBoardProps,
    type NodeBoardEmits,
} from './use-node-board'
import NodeBoardHeader from './node-board-header.vue'
import NodePreview from './node-preview.vue'

const props = defineProps<NodeBoardProps>()
const emit = defineEmits<NodeBoardEmits>()
const {
    result,
    executed,
    applying,
    previewing,
    error: failure,
    runBoard,
    cancelPreview,
    clearPreview,
    blocked,
} = useNodeBoard(props, (rule) => emit('apply', rule))
const join = props.rule.kind === 'JOIN'
const sides = [
    { label: '左表', key: 'from', columns: 'fields' },
    { label: '右表', key: 'to', columns: 'rightFields' },
] as const
const draft = shallowRef(props.rule)
const name = computed({
    get: () => draft.value.label ?? '',
    set: (label: string) => patch({ label }),
})
const choices = computed(() => inputOptions(props.nodes, props.rule))
const pairs = computed(() => joinKeys(draft.value))
let nextId = 0
const pairIds = ref(pairs.value.map(() => ++nextId))
const target = ref('')
const expanded = ref(true)
const inputViews = shallowRef<Preview[]>([])
const schemas = computed(() => inputViews.value.map((view) => view.fields))
const inputIndex = computed(() => draft.value.inputs.indexOf(target.value))
const previewTitle = computed(() => {
    if (!target.value) return name.value || (join ? '关联输出' : '合并输出')
    return join
        ? sides[inputIndex.value].label
        : '输入 ' + (inputIndex.value + 1)
})
const previewProblem = computed(() =>
    target.value ? '' : problem(draft.value)
)
const columns = computed(() => {
    const names = new Set(
        schemas.value.flatMap((side) => side.map((column) => column.name))
    )
    return Array.from(names, (name) => ({
        name,
        types: schemas.value.map(
            (side) => side.find((column) => column.name === name)?.type
        ),
    }))
})
const {
    loading,
    error,
    requestLatest: readInputs,
    cancel: cancelInputs,
} = useFlowRequest()

function show(input: string) {
    clearPreview()
    target.value = input
}
function patch(update: Partial<Rule>) {
    if (blocked.value) return
    draft.value = { ...draft.value, ...update }
    show('')
}
function setSide(index: number, id: string) {
    const inputs = [...draft.value.inputs]
    inputs[index] = id
    patch({
        inputs,
        fields: [],
        rightFields: [],
        mapping: [],
    })
    pairIds.value = [++nextId]
}
function swap() {
    const { inputs, fields, rightFields } = draft.value
    patch({
        inputs: [...inputs].reverse(),
        fields: rightFields,
        rightFields: fields,
        mapping: pairs.value.map(({ from, to }) => ({ from: to, to: from })),
    })
}
function setPair(index: number, key: 'from' | 'to', value: string) {
    patch({
        mapping: pairs.value.map((pair, i) =>
            i === index ? { ...pair, [key]: value } : pair
        ),
    })
}
function addPair() {
    pairIds.value.push(++nextId)
    patch({
        mapping: [...pairs.value, { from: '', to: '' }],
    })
}
function removePair(index: number) {
    pairIds.value.splice(index, 1)
    patch({ mapping: pairs.value.filter((_, i) => i !== index) })
}

function normalizeField(name: string, fields: Preview['fields']) {
    if (!name || fields.some((field) => field.name === name)) return name
    if (!name.startsWith('r_') || name.length === 2) return name
    const fallback = name.slice(2)
    return fields.some((field) => field.name === fallback) ? fallback : name
}
async function load() {
    show('')
    inputViews.value = []
    if (!props.canReadSource) return cancelInputs()
    const views = await readInputs((signal) =>
        Promise.all(
            draft.value.inputs.map((id) =>
                previewRules(props.nodes, id, false, signal)
            )
        )
    )
    if (!views) return
    inputViews.value = views
    if (join) {
        const left = views[0]?.fields ?? []
        const right = views[1]?.fields ?? []
        const fields = draft.value.fields?.map((field) =>
            normalizeField(field, left)
        )
        const mapping = draft.value.mapping?.map((pair) => ({
            from: normalizeField(pair.from, left),
            to: normalizeField(pair.to, right),
        }))
        if (
            JSON.stringify(fields) !== JSON.stringify(draft.value.fields) ||
            JSON.stringify(mapping) !== JSON.stringify(draft.value.mapping)
        )
            draft.value = { ...draft.value, fields, mapping }
    }
    if (views.some((view) => !view.fields.length))
        error.value = '请先完成上游节点配置。'
}
function handleCombineAction(action: PreviewAction) {
    if (action === 'apply') show('')
    void runBoard(action, draft.value, target.value || props.rule.id)
}
watch([() => props.canReadSource, () => draft.value.inputs.join('/')], load, {
    immediate: true,
})
</script>
<style scoped>
.ont-combine {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;
}
nav {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
    padding: 0 0 10px;
    margin-bottom: 14px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
nav button {
    margin: 0;
}
nav button:last-child {
    margin-left: auto;
}
.ont-config {
    flex: 1;
    min-height: 0;
    display: grid;
    grid-template-columns: minmax(370px, 37%) minmax(0, 1fr);
}
.el-form,
.ont-sample {
    padding: 16px;
    overflow: auto;
}
.ont-sample {
    display: flex;
    flex-direction: column;
}
.ont-sample > .ont-node-preview {
    flex: 1 0 220px;
    height: auto;
}
.ont-sample > .ont-collapsed {
    flex: 0 0 48px;
}
.ont-sample > :not(.ont-node-preview) {
    flex-shrink: 0;
}
.el-form {
    border-right: 1px solid var(--el-border-color-lighter);
}
.ont-sides,
.ont-pair {
    display: grid;
    align-items: center;
    gap: 8px;
}
.ont-sides {
    grid-template-columns: minmax(0, 1fr) auto;
}
.ont-sides button {
    grid-area: 1/2/3/3;
}
.ont-pair {
    grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr) auto;
    margin-bottom: 10px;
}
.ont-pair .el-button {
    margin: 0;
    padding: 4px;
}
.ont-union {
    margin-top: 18px;
}
.ont-mismatch {
    color: var(--el-color-danger);
}
.ont-prefix-hint {
    margin: 4px 0 0;
    font-size: 12px;
    line-height: 1.5;
    color: var(--el-text-color-secondary);
}
.el-collapse {
    margin-top: 14px;
}
p {
    color: var(--el-text-color-secondary);
}
h4 {
    margin: 0 0 12px;
}
@media (max-width: 1050px) {
    .ont-config {
        grid-template-columns: minmax(0, 1fr);
        display: block;
        overflow: auto;
    }
}
</style>
