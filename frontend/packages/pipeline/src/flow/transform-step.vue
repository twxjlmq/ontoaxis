<template>
    <div class="ont-step-form">
        <el-form-item
            v-if="step.kind === 'REUSE'"
            label="引用转换路径"
            required>
            <el-select
                :options="paths"
                :model-value="step.field"
                filterable
                placeholder="选择其他转换节点"
                @change="setField" />
        </el-form-item>
        <el-form-item
            v-if="multiLabel"
            :label="multiLabel"
            :required="multiRequired">
            <field-select
                :options="columns"
                :model-value="step.fields"
                filterable
                multiple
                clearable
                :placeholder="multiRequired ? '请选择列' : '留空使用全部行'"
                @change="(fields: string[]) => patch({ fields })" />
        </el-form-item>
        <el-form-item
            v-if="fieldLabel"
            :label="fieldLabel"
            required>
            <field-select
                :options="columns"
                :model-value="step.field"
                filterable
                placeholder="选择列"
                @change="setField" />
        </el-form-item>
        <el-form-item
            v-if="step.kind === 'UNPIVOT'"
            label="新列名（存储原列名）"
            required>
            <el-input
                :model-value="step.field"
                maxlength="128"
                placeholder="如 month"
                @update:model-value="setField" />
        </el-form-item>
        <el-form-item
            v-if="step.kind === 'WINDOW' || grouped"
            label="计算方式"
            required>
            <el-select
                :model-value="step.operator"
                @change="setOperator">
                <el-option
                    v-for="(name, op) in step.kind === 'WINDOW'
                        ? windows
                        : aggregates"
                    :key="op"
                    :label="name + ' · ' + op"
                    :value="op" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="needsColumn"
            label="取值列"
            required>
            <field-select
                :options="columns"
                :model-value="step.expression?.value"
                filterable
                @change="
                    (value: string) =>
                        patch({ expression: { op: 'COLUMN', value } })
                " />
        </el-form-item>
        <el-form-item
            v-if="targetLabel"
            :label="targetLabel"
            required>
            <el-input
                :model-value="step.target"
                maxlength="128"
                placeholder="输入列名"
                @update:model-value="(target: string) => patch({ target })" />
        </el-form-item>
        <expression-editor
            v-if="step.expression && ['FILTER', 'DERIVE'].includes(step.kind)"
            :model-value="step.expression"
            :columns
            :parameters
            :references
            :label="step.kind === 'FILTER' ? '条件' : '表达式'"
            @update:model-value="(expression) => patch({ expression })" />
        <el-text
            v-if="grouped"
            type="info">
            {{
                step.kind === 'AGGREGATE'
                    ? '连续的聚合步骤共用首步分组列，每步生成一项指标。'
                    : '连续的透视步骤共用首步的分组列和透视列，每步指定一个值。'
            }}
        </el-text>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElFormItem, ElInput, ElSelect, ElOption, ElText } from 'element-plus'
import ExpressionEditor from './expression-editor.vue'
import FieldSelect from './field-select.vue'
import { type Option, type Step } from './transform-functions'

const { columns, parameters, paths, references, continuation } = defineProps<{
    columns: Option[]
    parameters: Option[]
    paths: Option[]
    references: Option[]
    continuation: boolean
}>()
const step = defineModel<Step>({ required: true })
const aggregates = {
    SUM: '求和',
    AVG: '平均值',
    MIN: '最小值',
    MAX: '最大值',
    COUNT: '计数',
    COUNT_DISTINCT: '去重计数',
}
const windows = {
    ROW_NUMBER: '行号',
    RANK: '排名',
    DENSE_RANK: '连续排名',
    LAG: '上一行',
    LEAD: '下一行',
    SUM: '累计求和',
}
const grouped = computed(() => ['PIVOT', 'AGGREGATE'].includes(step.value.kind))
const multiRequired = computed(() =>
    ['SELECT', 'DROP', 'UNPIVOT'].includes(step.value.kind)
)
const multiLabel = computed(() => {
    switch (step.value.kind) {
        case 'SELECT':
            return '保留列（按选择顺序）'
        case 'DROP':
            return '删除列'
        case 'UNPIVOT':
            return '转成行的列'
        case 'WINDOW':
            return '分区列'
        case 'PIVOT':
        case 'AGGREGATE':
            return continuation ? '' : '分组列'
    }
})
const fieldLabel = computed(() => {
    switch (step.value.kind) {
        case 'RENAME':
            return '原列'
        case 'EXPLODE':
            return '数组列'
        case 'WINDOW':
            return '排序列（升序）'
        case 'PIVOT':
            return continuation ? '' : '透视列（文本）'
        case 'AGGREGATE':
            return '指标列'
    }
})
const targetLabel = computed(() => {
    switch (step.value.kind) {
        case 'PIVOT':
            return '透视值（同时作为输出列名）'
        case 'UNPIVOT':
            return '新列名（存储原列值）'
        case 'DERIVE':
        case 'RENAME':
        case 'WINDOW':
        case 'AGGREGATE':
        case 'EXPLODE':
            return '输出列名'
    }
})
const needsColumn = computed(
    () =>
        step.value.kind === 'PIVOT' ||
        (step.value.kind === 'WINDOW' &&
            ['SUM', 'LAG', 'LEAD'].includes(step.value.operator ?? ''))
)
function patch(change: Partial<Step>) {
    step.value = { ...step.value, ...change }
}
function setField(field: string) {
    patch({ field })
}
function setOperator(operator: string) {
    const usesValue =
        step.value.kind === 'PIVOT' ||
        (step.value.kind === 'WINDOW' &&
            ['SUM', 'LAG', 'LEAD'].includes(operator))
    patch({
        operator,
        expression: usesValue ? step.value.expression : undefined,
    })
}
</script>
<style scoped>
.ont-step-form {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(200px, 100%), 1fr));
    column-gap: 12px;
    align-items: start;
}
.ont-step-form > :not(.el-form-item) {
    grid-column: 1/-1;
    justify-self: stretch;
}
</style>
