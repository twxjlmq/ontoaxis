<template>
    <el-form
        label-position="top"
        :disabled="!editable || !canReadSource">
        <el-alert
            v-if="!canReadSource"
            title="缺少来源查看权限，仅显示已保存的规则配置。"
            type="info"
            :closable="false" />
        <el-form-item
            v-if="rule.kind !== 'OUTPUT'"
            label="显示名称">
            <el-input
                :model-value="rule.label ?? ''"
                maxlength="512"
                aria-label="显示名称"
                :placeholder="
                    rule.kind === 'SOURCE'
                        ? '留空时显示所选原始表'
                        : '默认显示节点类型'
                "
                @update:model-value="
                    updateRule({ label: $event || undefined })
                " />
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'SOURCE'"
            label="原始表"
            required>
            <table-select
                :rule="rule"
                @change="updateRule" />
        </el-form-item>
        <el-form-item
            v-for="i in inputCount(rule.kind)"
            :key="i"
            label="上游节点"
            required>
            <el-select
                :model-value="rule.inputs[i - 1]"
                filterable
                clearable
                aria-label="上游节点"
                :disabled="i === 2 && !rule.inputs[0]"
                placeholder="选择或连接上游"
                @change="setInput(i - 1, $event)">
                <el-option
                    v-for="item in upstream"
                    :key="item.value"
                    :value="item.value"
                    :label="item.label"
                    :disabled="
                        rule.inputs.includes(item.value) &&
                        rule.inputs[i - 1] !== item.value
                    " />
            </el-select>
        </el-form-item>
        <flow-load-error
            v-if="error"
            :message="error"
            @retry="load" />
        <p v-if="loading">读取字段…</p>
        <el-form-item
            v-if="rule.kind === 'SOURCE' || rule.kind === 'SELECT'"
            label="读取字段"
            :required="rule.kind === 'SELECT'">
            <el-select
                :model-value="rule.fields"
                aria-label="读取字段"
                multiple
                filterable
                clearable
                collapse-tags
                collapse-tags-tooltip
                :multiple-limit="50"
                :placeholder="
                    rule.kind === 'SOURCE'
                        ? '默认使用已登记字段'
                        : '按顺序选择字段'
                "
                @change="updateRule({ fields: $event })">
                <field-options :fields="left" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'DEDUP' || rule.kind === 'AGGREGATE'"
            :label="rule.kind === 'DEDUP' ? '去重键' : '分组字段'"
            :required="rule.kind === 'DEDUP'">
            <el-select
                :model-value="rule.keys"
                multiple
                filterable
                clearable
                :multiple-limit="10"
                :placeholder="
                    rule.kind === 'DEDUP' ? '选择去重键' : '留空时整体聚合'
                "
                @change="updateRule({ keys: $event })">
                <el-option
                    v-for="f in left"
                    :key="f.name"
                    :value="f.name" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="!['SELECT', 'OUTPUT', 'SOURCE'].includes(rule.kind)"
            :label="fieldLabel"
            required>
            <el-select
                filterable
                :model-value="rule.field"
                :aria-label="fieldLabel"
                placeholder="选择上游字段"
                @change="updateRule({ field: $event })">
                <field-options :fields="left" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="operators[rule.kind]"
            label="处理方式"
            required>
            <el-select
                :model-value="rule.operator"
                aria-label="处理方式"
                @change="changeOperator">
                <el-option
                    v-for="(text, code) in operators[rule.kind]"
                    :key="code"
                    :value="code"
                    :label="text" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'CALCULATE'"
            label="参与计算的另一列">
            <el-select
                filterable
                clearable
                :model-value="rule.other"
                placeholder="留空时使用固定值"
                @change="changeOther">
                <field-options :fields="left" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="valueLabel"
            :label="valueLabel"
            required>
            <el-input
                :model-value="rule.value"
                :aria-label="valueLabel"
                maxlength="256"
                :placeholder="'输入' + valueLabel"
                @update:model-value="updateRule({ value: $event })" />
        </el-form-item>
        <el-form-item
            v-if="
                ['CALCULATE', 'RENAME', 'AGGREGATE', 'UNIT'].includes(rule.kind)
            "
            label="输出字段名"
            required>
            <el-input
                :model-value="rule.target"
                maxlength="128"
                placeholder="输入新的字段名称"
                @update:model-value="updateRule({ target: $event })" />
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'QUALITY'"
            label="未通过时"
            required>
            <el-select
                :model-value="rule.value"
                @change="updateRule({ value: $event })">
                <el-option
                    label="拒收"
                    value="REJECT" />
                <el-option
                    label="隔离"
                    value="ISOLATE" />
                <el-option
                    label="告警"
                    value="WARN" />
            </el-select>
            <p>请将质量检查放在输出前，最多可连续配置四项。</p>
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'MAP'"
            label="编码映射"
            required>
            <div
                v-for="(pair, index) in rule.mapping"
                :key="index"
                class="ont-map-row">
                <el-input
                    :model-value="pair.from"
                    aria-label="原值"
                    placeholder="原值"
                    maxlength="256"
                    @update:model-value="
                        map(index, { ...pair, from: $event })
                    " />
                <ont-icon name="lucide:arrow-right" />
                <el-input
                    :model-value="pair.to"
                    aria-label="目标值"
                    placeholder="目标值"
                    maxlength="256"
                    @update:model-value="map(index, { ...pair, to: $event })" />
                <el-button
                    v-if="editable"
                    link
                    aria-label="删除映射"
                    @click="map(index)">
                    <ont-icon name="lucide:x" />
                </el-button>
            </div>
            <el-button
                v-if="editable"
                link
                type="primary"
                :disabled="(rule.mapping?.length ?? 0) >= 50"
                @click="
                    updateRule({
                        mapping: [
                            ...(rule.mapping ?? []),
                            { from: '', to: '' },
                        ],
                    })
                ">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加映射
            </el-button>
        </el-form-item>
        <el-form-item
            v-if="rule.kind === 'OUTPUT'"
            label="数据集名称">
            <el-input
                :model-value="rule.label"
                maxlength="100"
                placeholder="默认使用管道名称"
                @update:model-value="updateRule({ label: $event })" />
        </el-form-item>
        <output-fields
            v-if="
                rule.kind === 'OUTPUT' && (left.length || rule.mapping?.length)
            "
            :fields="left"
            :mapping="rule.mapping"
            :editable="editable && canReadSource && !!left.length"
            @change="updateRule({ mapping: $event })" />
        <p v-if="rule.kind === 'DATE'">将选中的字段转换为日期。</p>
        <p v-if="rule.kind === 'CALCULATE'">
            计算结果为双精度浮点数。
            <template v-if="rule.operator === 'DIVIDE'">
                固定除数不能为零。用字段作除数时，零值对应的结果为空，可在输出前增加必填检查。
            </template>
        </p>
        <p v-if="rule.kind === 'UNIT'">
            按倍数相乘。整数和定点小数根据换算倍数的小数位保留精度。
        </p>
        <el-alert
            v-if="problem(rule)"
            :title="problem(rule)"
            type="warning"
            :closable="false" />
    </el-form>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElButton,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { type Rule, type Field, upstreamFields, fetchFields } from './api'
import { inputCount, operators, problem, inputOptions } from './rules'
import TableSelect from './table-select.vue'
import { useFlowRequest } from './use-flow-request'
import FlowLoadError from './flow-load-error.vue'
import FieldOptions from './field-options.vue'
import OutputFields from './output-fields.vue'

const { nodes, rule, editable, canReadSource } = defineProps<{
    rule: Rule
    nodes: Rule[]
    editable: boolean
    canReadSource: boolean
}>()
const emit = defineEmits<{ change: [value: Rule] }>()
const updateRule = (data: Partial<Rule>) => emit('change', { ...rule, ...data })
const upstream = computed(() => inputOptions(nodes, rule))
function setInput(i: number, value?: string) {
    const inputs = [...rule.inputs]
    if (value) inputs[i] = value
    else inputs.splice(i, 1)
    updateRule({
        inputs,
        fields: [],
        field: undefined,
        other: undefined,
        keys: [],
    })
}
function changeOperator(operator: string) {
    updateRule({
        operator,
        value: ['IS_NULL', 'NOT_NULL'].includes(operator)
            ? undefined
            : rule.value,
    })
}
function changeOther(other?: string) {
    const value = other ? undefined : rule.value
    updateRule({ other: other || undefined, value })
}
function map(index: number, pair?: { from: string; to: string }) {
    const mapping = [...(rule.mapping ?? [])]
    if (pair) mapping[index] = pair
    else mapping.splice(index, 1)
    updateRule({ mapping })
}
const fieldLabel = computed(() =>
    rule.kind === 'DEDUP' ? '优先级字段' : '处理字段'
)
const valueLabel = computed(() => {
    switch (rule.kind) {
        case 'FILL':
            return '替代值'
        case 'FILTER':
            return ['IS_NULL', 'NOT_NULL'].includes(rule.operator ?? '')
                ? ''
                : '比较值'
        case 'CALCULATE':
            return rule.other ? '' : '固定值'
        case 'UNIT':
            return '换算倍数'
        default:
            return ''
    }
})

type Column = Pick<Field, 'name' | 'type'>
const left = ref<Column[]>([])
const { loading, error, requestLatest, cancel } = useFlowRequest()
async function load() {
    left.value = []
    if (!canReadSource) return cancel()
    const { kind, sourceId, tableId, inputs } = rule
    if (kind === 'SOURCE' && sourceId && tableId) {
        const columns = await requestLatest((signal) =>
            fetchFields(sourceId, tableId, signal)
        )
        if (columns) left.value = columns
        return
    }
    if (!inputs.length) return cancel()
    const preview = await requestLatest((signal) =>
        upstreamFields(nodes, inputs[0], signal)
    )
    if (!preview) return
    if (!preview.length) error.value = '请先完成上游节点的配置。'
    left.value = preview
}
watch(
    () =>
        [canReadSource, rule.sourceId, rule.tableId, ...rule.inputs].join('/'),
    load,
    {
        immediate: true,
    }
)
</script>
<style scoped>
.ont-map-row {
    display: flex;
    gap: 6px;
    align-items: center;
    width: 100%;
    margin-bottom: 8px;
}
p {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    line-height: 1.6;
}
</style>
