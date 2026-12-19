<template>
    <ont-management-dialog
        width="min(690px,96vw)"
        :title="item ? '编辑评估器' : '添加评估器'"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item
                label="指标名称"
                required>
                <el-input
                    v-model="form.name"
                    maxlength="64"
                    placeholder="在结果表中显示的列名" />
            </el-form-item>
            <el-form-item label="适用目标">
                <el-select
                    v-model="selected"
                    multiple
                    clearable
                    placeholder="全部目标">
                    <el-option
                        v-for="(t, index) in targets"
                        :key="t.name"
                        :label="t.name"
                        :value="index + 1" />
                </el-select>
            </el-form-item>
            <div class="mapping">
                <el-form-item label="实测值">
                    <el-select
                        v-model="form.block"
                        filterable
                        :loading="loading"
                        :disabled="!onlyLogic"
                        placeholder="最终输出">
                        <el-option
                            label="最终输出"
                            value="" />
                        <el-option
                            v-for="name in blocks"
                            :key="name"
                            :label="'步骤 · ' + name"
                            :value="name" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="预期值"
                    :required="!usesGrader(form)">
                    <el-select
                        v-model="expected"
                        :clearable="usesGrader(form)"
                        placeholder="选择用例列"
                        @clear="expected = ''">
                        <el-option
                            v-for="c in columns"
                            :key="c"
                            :value="c" />
                    </el-select>
                </el-form-item>
            </div>
            <el-alert
                v-if="error"
                :closable="false"
                type="warning"
                :title="error">
                <el-button
                    link
                    @click="retry++">
                    重试
                </el-button>
            </el-alert>
            <el-button
                v-if="canGenerate"
                link
                type="primary"
                class="ont-generate"
                @click="generating = true">
                <template #icon><ont-icon name="lucide:sparkles" /></template>
                AI 生成评估函数
            </el-button>
            <eval-text-fields
                v-model="form"
                mapped
                :disabled="false" />
            <el-form-item
                v-if="binary"
                label="目标值">
                <el-radio-group v-model="goal">
                    <el-radio :value="true">真</el-radio>
                    <el-radio :value="false">假</el-radio>
                </el-radio-group>
            </el-form-item>
            <el-alert
                v-if="issue"
                type="info"
                :closable="false"
                :title="issue" />
        </el-form>
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                type="primary"
                :disabled="!!issue"
                @click="apply">
                确定
            </el-button>
        </template>
    </ont-management-dialog>
    <grader-dialog
        v-if="generating && canGenerate && graderDesigner"
        :designer="graderDesigner"
        @close="generating = false"
        @bind="bind" />
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElRadio,
    ElRadioGroup,
} from 'element-plus'
import { OntManagementDialog, OntIcon, usePermissions } from '@ontoaxis/ui'
import {
    useTools,
    type Definition,
    type FunctionSummary,
} from '../tools/bindings'
import GraderDialog from './grader-dialog.vue'
import { failureMessage } from '@ontoaxis/web'
import EvalTextFields from '../studio/eval-text-fields.vue'
import { usesGrader, evaluatorIssue } from '../studio/eval-case'
import type { LogicCase } from '../studio/eval-api'
import { readFunction } from '../logic/api'
import type { Metric, Target } from './api'
const { item, targets, columns } = defineProps<{
    item?: Metric
    targets: Target[]
    columns: string[]
}>()
const emit = defineEmits<{ apply: [metric: Metric]; close: [] }>()
const form = ref<LogicCase>({
    inputs: {},
    name: item?.name ?? '',
    expected: '',
    matchMode: item?.matchMode ?? 'EXACT',
    block: item?.block ?? '',
    ignoreCase: item?.ignoreCase,
    ignoreWhitespace: item?.ignoreWhitespace,
    threshold: item?.threshold,
    grader: item?.grader
        ? { ...item.grader, bindings: { ...item.grader.bindings } }
        : undefined,
})
const goal = ref(item?.goal ?? true),
    selected = ref([...(item?.targets ?? [])]),
    expected = ref(item?.expectedColumn ?? columns.at(-1) ?? '')
const { graderDesigner } = useTools()
const { can, canOperate } = usePermissions()
const generating = ref(false)
const canGenerate = computed(
    () =>
        graderDesigner &&
        can('system:llm-provider:execute') &&
        can('logic:function:read') &&
        canOperate(graderDesigner.path, 'create') &&
        (canOperate('/aip/evals', 'update') ||
            canOperate('/aip/logic', 'update'))
)
function bind(summary: FunctionSummary, output: Definition['outputType']) {
    form.value = {
        ...form.value,
        name: form.value.name.trim() || summary.name.slice(0, 64),
        matchMode: 'FUNCTION',
        grader: {
            resourceId: summary.id,
            version: summary.release,
            bindings: { actual: 'actual', expected: 'expected' },
            direction: 'MIN',
        },
        threshold: output === 'NUMBER' ? 1 : undefined,
    }
    goal.value = true
    if (!expected.value) expected.value = columns.at(-1) ?? ''
    generating.value = false
}
const applicable = computed(() =>
    targets.filter(
        (_, i) => !selected.value.length || selected.value.includes(i + 1)
    )
)
const onlyLogic = computed(
    () =>
        applicable.value.length > 0 &&
        applicable.value.every((t) => t.kind === 'LOGIC')
)
const binary = computed(
    () =>
        !['LEVENSHTEIN', 'ROUGE1'].includes(form.value.matchMode ?? '') &&
        (!usesGrader(form.value) || form.value.threshold == null)
)
const blocks = ref<string[]>([]),
    loading = ref(false),
    error = ref(''),
    retry = ref(0)
watch(
    [applicable, retry],
    async (_, __, clean) => {
        const controller = new AbortController()
        clean(() => controller.abort())
        blocks.value = []
        loading.value = false
        error.value = ''
        if (!onlyLogic.value) {
            form.value.block = ''
            return
        }
        loading.value = true
        try {
            const data = await Promise.all(
                applicable.value.map((t) =>
                    readFunction(t.resourceId, t.release, controller.signal)
                )
            )
            if (controller.signal.aborted) return
            const names = data.map((d) =>
                d.definition.blocks.map((b) => b.name)
            )
            blocks.value = names[0].filter((name) =>
                names.every((list) => list.includes(name))
            )
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
const issue = computed(() => {
    if (!form.value.name.trim() || form.value.name.trim() === '隔离场景')
        return '请填写指标名称，名称“隔离场景”已保留。'
    if (form.value.block && !blocks.value.includes(form.value.block))
        return '请选择适用于全部选中目标的步骤。'
    if (!usesGrader(form.value) && !expected.value) return '请选择预期值列。'
    if (
        form.value.matchMode === 'FUNCTION' &&
        !expected.value &&
        Object.values(form.value.grader?.bindings ?? {}).includes('expected')
    )
        return '请选择函数所需的预期值列。'
    return evaluatorIssue({ ...form.value, expected: expected.value })
})
function apply() {
    const f = form.value
    emit('apply', {
        name: f.name.trim(),
        matchMode: f.matchMode ?? 'EXACT',
        targets: selected.value,
        block: f.block ?? '',
        expectedColumn: expected.value || '',
        grader: f.grader,
        threshold: binary.value ? undefined : f.threshold,
        ignoreCase: f.matchMode === 'EXACT' && !!f.ignoreCase,
        ignoreWhitespace: f.matchMode === 'EXACT' && !!f.ignoreWhitespace,
        goal: !binary.value || goal.value,
    })
}
</script>
<style scoped>
.ont-generate {
    margin-bottom: 12px;
}
.mapping {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 200px), 1fr));
    gap: 0 16px;
}
</style>
