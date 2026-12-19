<template>
    <el-card
        shadow="never"
        :body-style="{
            padding: '14px',
            overflow: 'auto',
            height: '100%',
            boxSizing: 'border-box',
        }">
        <el-form
            label-position="top"
            :disabled="!editable"
            @submit.prevent>
            <div class="ont-row">
                <ont-icon name="lucide:log-in" />
                <b>输入</b>
                <el-button
                    v-if="editable"
                    link
                    type="primary"
                    :disabled="draft.inputs.length >= 24"
                    @click="addInput">
                    ＋ 添加输入
                </el-button>
            </div>
            <p v-if="!draft.inputs.length">尚无输入，可直接使用常量。</p>
            <div
                v-for="(p, i) in draft.inputs"
                :key="keyOf(p)"
                class="ont-input">
                <div class="ont-row">
                    <el-input
                        v-model="p.name"
                        aria-label="输入名称"
                        maxlength="64"
                        @focus="original = p.name"
                        @change="rename(p)" />
                    <el-select
                        :model-value="p.type"
                        aria-label="输入类型"
                        @change="changeInputType(p, $event)">
                        <el-option
                            v-for="(name, type) in inputTypes"
                            :key="type"
                            :value="type"
                            :label="name" />
                    </el-select>
                    <el-button
                        v-if="editable"
                        text
                        circle
                        aria-label="移除输入"
                        @click="removeInput(i)">
                        <ont-icon name="lucide:x" />
                    </el-button>
                </div>
                <template v-if="p.type === 'OBJECT_SET'">
                    <object-type-picker
                        :selected="p.typeId"
                        :current="typeLabel(p)"
                        @select="changeObjectType(p, $event)" />
                    <el-alert
                        v-if="p.typeId && metadata.get(p.typeId)?.error"
                        :title="metadata.get(p.typeId)?.error"
                        type="error"
                        :closable="false">
                        <el-button
                            link
                            @click="load(p.typeId)">
                            重新加载属性
                        </el-button>
                    </el-alert>
                    <el-skeleton
                        v-else-if="p.typeId && !metadata.has(p.typeId)"
                        :rows="1"
                        animated />
                </template>
                <el-input
                    v-model="p.description"
                    aria-label="输入说明"
                    placeholder="输入说明（可选）"
                    maxlength="1000" />
            </div>
            <el-divider />
            <div class="ont-row">
                <ont-icon name="lucide:blocks" />
                <b>计算步骤</b>
                <small>{{ draft.blocks.length }} / 40</small>
            </div>
            <el-card
                shadow="never"
                v-for="(block, i) in draft.blocks"
                :key="keyOf(block)"
                :body-style="{ padding: '12px' }"
                class="ont-block">
                <div class="ont-row">
                    <el-tag type="info">{{ i + 1 }}</el-tag>
                    <el-input
                        v-model="block.name"
                        aria-label="步骤名称"
                        maxlength="64"
                        @focus="original = block.name"
                        @change="rename(block)" />
                    <template v-if="editable">
                        <el-button
                            text
                            circle
                            aria-label="上移步骤"
                            :disabled="!canMove(i - 1)"
                            @click="swap(i - 1)">
                            <ont-icon name="lucide:arrow-up" />
                        </el-button>
                        <el-button
                            text
                            circle
                            aria-label="下移步骤"
                            :disabled="!canMove(i)"
                            @click="swap(i)">
                            <ont-icon name="lucide:arrow-down" />
                        </el-button>
                        <el-button
                            text
                            circle
                            aria-label="移除步骤"
                            @click="removeBlock(i)">
                            <ont-icon name="lucide:x" />
                        </el-button>
                    </template>
                </div>
                <el-select
                    v-model="block.operator"
                    filterable
                    aria-label="选择运算"
                    @change="changeOperator(block, i)">
                    <el-option-group
                        v-for="(items, category) in groups"
                        :key="category"
                        :label="category">
                        <el-option
                            v-for="(name, op) in items"
                            :key="op"
                            :value="op"
                            :label="name + ' · ' + op" />
                    </el-option-group>
                </el-select>
                <p v-if="block.operator === 'AGGREGATE_2D'">
                    横轴键和数值按顺序配对。两个列表须等长，横轴键不能重复。
                </p>
                <p v-if="block.operator === 'AGGREGATE_3D'">
                    三个列表按顺序配对，长度须一致。每个横轴键与分段键的组合只能出现一次。
                </p>
                <set-arguments
                    v-if="setOperator(block.operator)"
                    :inputs="sets"
                    :operator="block.operator"
                    :fields="setFields(block)"
                    v-model="block.arguments" />
                <template v-else>
                    <div
                        class="ont-argument"
                        v-for="(arg, j) in block.arguments"
                        :key="keyOf(arg)">
                        <small>{{ labels(block.operator)[j] }}</small>
                        <div class="ont-row">
                            <el-select
                                v-model="arg.kind"
                                aria-label="参数来源"
                                class="ont-kind"
                                @change="arg.value = ''">
                                <el-option
                                    label="引用"
                                    value="REF" />
                                <el-option
                                    v-for="(name, type) in constants"
                                    :key="type"
                                    :value="type"
                                    :label="name" />
                            </el-select>
                            <el-select
                                v-if="arg.kind === 'REF'"
                                v-model="arg.value"
                                aria-label="选择引用"
                                filterable
                                placeholder="选择输入或步骤"
                                no-data-text="请先添加输入或使用常量">
                                <el-option
                                    v-for="p in scalarInputs"
                                    :key="keyOf(p)"
                                    :label="p.name + ' · ' + inputTypes[p.type]"
                                    :value="p.name" />
                                <el-option
                                    v-for="prior in draft.blocks.slice(0, i)"
                                    :key="keyOf(prior)"
                                    :label="prior.name + ' · 步骤'"
                                    :value="prior.name" />
                            </el-select>
                            <value-input
                                v-else
                                v-model="arg.value"
                                :type="arg.kind"
                                :label="labels(block.operator)[j] + '常量'" />
                        </div>
                    </div>
                </template>
            </el-card>
            <el-button
                v-if="editable"
                class="ont-add"
                type="primary"
                plain
                :disabled="draft.blocks.length >= 40"
                @click="addBlock">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加步骤
            </el-button>
            <el-divider />
            <div class="ont-row">
                <ont-icon name="lucide:log-out" />
                <b>输出</b>
            </div>
            <p>
                {{
                    draft.blocks.length
                        ? '返回最后一步 ' +
                          draft.blocks.at(-1)?.name +
                          ' 的结果。'
                        : '函数将返回最后一步的结果。'
                }}
            </p>
            <el-select
                v-model="draft.outputType"
                aria-label="输出类型">
                <el-option
                    v-for="(name, type) in types"
                    :key="type"
                    :value="type"
                    :label="name" />
            </el-select>
        </el-form>
    </el-card>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElAlert,
    ElSkeleton,
    ElCard,
    ElButton,
    ElDivider,
    ElForm,
    ElInput,
    ElMessage,
    ElOption,
    ElOptionGroup,
    ElSelect,
    ElTag,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Block, Definition } from './api'
import {
    groups,
    constants,
    setArguments,
    setOperator,
    types,
    inputTypes,
    labels,
    argumentsFor,
    values,
    keyOf,
} from './operators'
import SetArguments from './set-arguments.vue'
import ObjectTypePicker from './object-type-picker.vue'
import { useObjectTypes } from './use-object-types'
import ValueInput from './value-input.vue'
defineProps<{ editable: boolean }>()
const draft = defineModel<Definition>({ required: true })
const inputs = defineModel<Record<string, string>>('inputs', { required: true })
type Input = Definition['inputs'][number]
const sets = computed(() =>
    draft.value.inputs.filter((p) => p.type === 'OBJECT_SET')
)
const scalarInputs = computed(() =>
    draft.value.inputs.filter((p) => p.type !== 'OBJECT_SET')
)
const { types: metadata, load } = useObjectTypes(() => sets.value)
function typeLabel(input: Input) {
    const type = input.typeId ? metadata.get(input.typeId) : undefined
    return type?.error ? '类型不可用' : type?.name
}
function setFields(block: Block) {
    const input = sets.value.find((p) => p.name === block.arguments[0]?.value)
    return metadata.get(input?.typeId ?? '')?.fields ?? []
}

function changeInputType(input: Input, type: Input['type']) {
    if (type === input.type) return
    if (type === 'OBJECT_SET' || input.type === 'OBJECT_SET') {
        delete input.typeId
        for (const block of draft.value.blocks) {
            if (
                setOperator(block.operator) &&
                block.arguments[0]?.value === input.name
            ) {
                block.arguments = setArguments(block.operator, '')
            } else {
                for (const arg of block.arguments)
                    if (arg.kind === 'REF' && arg.value === input.name)
                        arg.value = ''
            }
        }
        clearSearch(input.name)
    }
    input.type = type
}

function clearSearch(name: string) {
    inputs.value[name] = ''
    for (const test of draft.value.tests) test.inputs[name] = ''
}

function changeObjectType(input: Input, typeId: string) {
    if (typeId === input.typeId) return
    if (input.typeId) clearSearch(input.name)
    input.typeId = typeId
    for (const block of draft.value.blocks) {
        if (
            setOperator(block.operator) &&
            block.arguments[0]?.value === input.name
        )
            block.arguments = setArguments(block.operator, input.name)
    }
}

let original = ''
function unique(prefix: string) {
    const names = [...draft.value.inputs, ...draft.value.blocks].map(
        (item) => item.name
    )
    let n = 1
    while (names.includes(prefix + n)) n++
    return prefix + n
}
function addInput() {
    draft.value.inputs.push({
        name: unique('input'),
        type: 'NUMBER',
        description: '',
    })
    syncInputs()
}
function changeOperator(block: Block, index: number) {
    if (setOperator(block.operator)) {
        const selected =
            sets.value.find((p) => p.name === block.arguments[0]?.value) ??
            sets.value[0]
        const args = setArguments(block.operator, selected?.name ?? '')
        const old = block.arguments
        if (
            selected &&
            old[0]?.value === selected.name &&
            old.length >= 4 &&
            args.length >= 4
        ) {
            args[1] = old[1]
            args.splice(-2, 2, ...old.slice(-2))
        }
        block.arguments = args
    } else block.arguments = argumentsFor(block.operator)
    if (index !== draft.value.blocks.length - 1) return
    if (block.operator === 'SET_COUNT') draft.value.outputType = 'NUMBER'
    if (
        block.operator === 'AGGREGATE_2D' ||
        block.operator === 'SET_AGGREGATE_2D'
    )
        draft.value.outputType = 'AGGREGATION_2D'
    if (
        block.operator === 'AGGREGATE_3D' ||
        block.operator === 'SET_AGGREGATE_3D'
    )
        draft.value.outputType = 'AGGREGATION_3D'
}
function addBlock() {
    if (
        !draft.value.blocks.length &&
        sets.value.length &&
        !scalarInputs.value.length
    ) {
        draft.value.blocks.push({
            name: unique('step'),
            operator: 'SET_COUNT',
            arguments: setArguments('SET_COUNT', sets.value[0].name),
        })
        draft.value.outputType = 'NUMBER'
        return
    }
    const args = argumentsFor('VALUE')
    args[0].value =
        draft.value.blocks.at(-1)?.name ?? scalarInputs.value[0]?.name ?? ''
    draft.value.blocks.push({
        name: unique('step'),
        operator: 'VALUE',
        arguments: args,
    })
}
// 改名时同步已有测试、试算值与后续步骤引用，避免静默改变计算含义。
function syncInputs(oldName?: string, newName?: string) {
    function align(data: Record<string, string>) {
        if (oldName && newName && Object.hasOwn(data, oldName))
            data[newName] = data[oldName]
        return values(draft.value, data)
    }
    inputs.value = align(inputs.value)
    for (const test of draft.value.tests) test.inputs = align(test.inputs)
}
function rename(item: { name: string }) {
    const items = [...draft.value.inputs, ...draft.value.blocks]
    if (
        !/^[A-Za-z][A-Za-z0-9_]{0,63}$/.test(item.name) ||
        items.some((p) => p !== item && p.name === item.name)
    ) {
        item.name = original
        ElMessage.warning('名称须唯一，以字母开头，仅含字母、数字、下划线')
        return
    }
    for (const block of draft.value.blocks)
        for (const a of block.arguments) {
            if (a.kind === 'REF' && a.value === original) a.value = item.name
        }
    if ('type' in item) syncInputs(original, item.name)
}
function referenced(name: string) {
    const found = draft.value.blocks.find((b) =>
        b.arguments.some((a) => a.kind === 'REF' && a.value === name)
    )
    if (found)
        ElMessage.warning('请先移除 ' + found.name + ' 对 ' + name + ' 的引用')
    return !!found
}
function removeInput(index: number) {
    if (referenced(draft.value.inputs[index].name)) return
    draft.value.inputs.splice(index, 1)
    syncInputs()
}
function removeBlock(index: number) {
    if (!referenced(draft.value.blocks[index].name))
        draft.value.blocks.splice(index, 1)
}
function canMove(index: number) {
    const blocks = draft.value.blocks
    return (
        index >= 0 &&
        index + 1 < blocks.length &&
        !blocks[index + 1].arguments.some(
            (a) => a.kind === 'REF' && a.value === blocks[index].name
        )
    )
}
function swap(i: number) {
    const blocks = draft.value.blocks
    blocks.splice(i, 2, blocks[i + 1], blocks[i])
}
</script>
<style scoped>
.ont-row {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-row b {
    margin-right: auto;
}
.ont-row > * {
    min-width: 0;
}
.ont-row button + button {
    margin-left: 0;
}
.ont-input,
.ont-block,
.ont-add {
    margin-top: 12px;
}
.ont-input,
.ont-argument {
    display: grid;
    gap: 6px;
}
.ont-block .ont-row + *,
.ont-argument {
    margin-top: 10px;
}
.ont-add {
    width: 100%;
}
.ont-kind {
    flex: 0 0 104px;
}
p,
small {
    color: var(--el-text-color-secondary);
    overflow-wrap: anywhere;
}
p {
    font-size: 13px;
}
</style>
