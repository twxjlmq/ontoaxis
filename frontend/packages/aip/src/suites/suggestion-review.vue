<template>
    <ont-management-dialog
        title="审核生成建议"
        width="min(94vw,860px)"
        description="逐项核对并勾选要加入的内容。评估器默认检查全部目标的最终输出，加入后可在编辑器中调整。"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <section
                v-for="(row, i) in cases"
                :key="row.key">
                <el-checkbox v-model="row.selected">
                    用例 {{ i + 1 }}
                </el-checkbox>
                <el-input
                    v-model="row.item.name"
                    :aria-label="'建议用例名称 ' + (i + 1)"
                    :disabled="!row.selected"
                    maxlength="64" />
                <div class="ont-form-grid">
                    <el-form-item
                        v-for="column in shared"
                        :key="column"
                        :label="
                            column +
                            (expected.includes(column) ? ' · 预期' : '')
                        ">
                        <el-input
                            v-model="row.item.values[column]"
                            :aria-label="'建议用例 ' + (i + 1) + ' · ' + column"
                            :disabled="!row.selected"
                            type="textarea"
                            :autosize="{ minRows: 1, maxRows: 4 }"
                            :maxlength="
                                expected.includes(column) ? 1000 : 2000
                            " />
                    </el-form-item>
                </div>
            </section>
            <section
                v-for="(row, i) in metrics"
                :key="row.key">
                <el-checkbox v-model="row.selected">
                    评估器 {{ i + 1 }}
                </el-checkbox>
                <el-input
                    v-model="row.item.name"
                    :aria-label="'建议评估器名称 ' + (i + 1)"
                    :disabled="!row.selected"
                    maxlength="64" />
                <div class="ont-form-grid">
                    <el-form-item label="判定方式">
                        <el-select
                            v-model="row.item.matchMode"
                            :disabled="!row.selected"
                            @change="changeMode(row.item)">
                            <el-option
                                v-for="mode in suggestedModes"
                                :key="mode"
                                :label="matchModes[mode]"
                                :value="mode" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="预期结果列">
                        <el-select
                            v-model="row.item.expectedColumn"
                            :disabled="!row.selected">
                            <el-option
                                v-for="column in expected"
                                :key="column"
                                :label="column"
                                :value="column" />
                        </el-select>
                    </el-form-item>
                    <el-form-item
                        v-if="
                            row.item.matchMode === 'LEVENSHTEIN' ||
                            row.item.matchMode === 'ROUGE1'
                        "
                        :label="
                            row.item.matchMode === 'ROUGE1'
                                ? 'F1 下限'
                                : '编辑距离上限'
                        ">
                        <el-input-number
                            v-model="row.item.threshold"
                            :disabled="!row.selected"
                            :min="0"
                            :step="row.item.matchMode === 'ROUGE1' ? 0.05 : 1"
                            :max="row.item.matchMode === 'ROUGE1' ? 1 : 1000" />
                    </el-form-item>
                </div>
            </section>
            <el-alert
                v-if="issue"
                :title="issue"
                type="warning"
                :closable="false" />
        </el-form>
        <template #footer>
            <el-button @click="emit('back')">返回调整要求</el-button>
            <el-button
                type="primary"
                :disabled="!!issue"
                @click="apply">
                加入草稿（{{ chosenCases.length + chosenMetrics.length }}）
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElOption,
    ElSelect,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { matchModes } from '../studio/eval-api'
import { evaluatorIssue } from '../studio/eval-case'
import type { Definition, Metric, TestCase } from './api'
import { suggestedModes, type suggest } from './suggestion-api'
const { definition, proposal, columns, shared, expected, replacePlaceholder } =
    defineProps<{
        definition: Definition
        proposal: Awaited<ReturnType<typeof suggest>>
        columns: string[]
        shared: string[]
        expected: string[]
        replacePlaceholder: boolean
    }>()
const emit = defineEmits<{
    apply: [cases: TestCase[], metrics: Metric[]]
    back: []
    close: []
}>()
const emptyColumns = columns.map((column) => [column, ''] as const)
const defaults = Object.fromEntries(emptyColumns)
const proposedCases = proposal.cases.map((item) => ({
    key: 'case-' + item.name,
    selected: true,
    item: {
        ...item,
        values: { ...defaults, ...item.values },
    },
}))
const cases = ref(proposedCases)
const metrics = ref(
    proposal.metrics.map((item) => ({
        key: 'metric-' + item.name,
        selected: true,
        item: { ...item },
    }))
)
const chosenCases = computed(() =>
    cases.value.filter((r) => r.selected).map((r) => r.item)
)
const chosenMetrics = computed(() =>
    metrics.value.filter((r) => r.selected).map((r) => r.item)
)
function changeMode(item: Metric) {
    item.threshold =
        item.matchMode === 'ROUGE1'
            ? 0.8
            : item.matchMode === 'LEVENSHTEIN'
              ? 1
              : undefined
}
function validNames(current: { name: string }[], selected: { name: string }[]) {
    const names = new Set(current.map((i) => i.name.trim()))
    for (const row of selected) {
        const name = row.name.trim()
        if (!name || names.has(name)) return false
        names.add(name)
    }
    return true
}
const issue = computed(() => {
    if (!chosenCases.value.length && !chosenMetrics.value.length)
        return '请勾选要加入的建议。'
    if (
        !validNames(
            replacePlaceholder ? [] : definition.cases,
            chosenCases.value
        )
    )
        return '用例名称不能为空或与已有用例重复。'
    if (
        !validNames(
            [...definition.metrics, { name: '隔离场景' }],
            chosenMetrics.value
        )
    )
        return '评估器名称不能为空或与已有指标重复。'
    for (const metric of chosenMetrics.value) {
        for (const item of chosenCases.value.length
            ? chosenCases.value
            : [undefined]) {
            const message = evaluatorIssue({
                ...metric,
                inputs: {},
                expected: item ? item.values[metric.expectedColumn] : '预期',
            })
            if (message) return metric.name + ' · ' + message
        }
    }
    return ''
})
function apply() {
    if (issue.value) return
    emit(
        'apply',
        chosenCases.value.map((c) => ({ ...c, name: c.name.trim() })),
        chosenMetrics.value.map((m) => ({ ...m, name: m.name.trim() }))
    )
}
</script>
<style scoped>
section {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    align-items: center;
    gap: 12px;
}
section + section {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 14px;
}
.ont-form-grid {
    grid-column: 1/-1;
}
</style>
