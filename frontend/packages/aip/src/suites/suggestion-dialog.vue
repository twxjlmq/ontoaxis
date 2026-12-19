<template>
    <suggestion-review
        v-if="proposal"
        :proposal="proposal"
        :definition="definition"
        :columns="columns"
        :shared="shared"
        :expected="expected"
        :replace-placeholder="replacePlaceholder"
        @apply="(cases, metrics) => emit('apply', cases, metrics)"
        @close="emit('close')"
        @back="proposal = undefined" />
    <ont-management-dialog
        v-else
        title="AI 生成用例和评估器"
        description="描述目标函数的行为和要覆盖的场景。确认后调用一次模型，审核建议后再加入草稿。"
        width="min(94vw,760px)"
        :busy="sending"
        @close="emit('close')">
        <el-form
            :disabled="sending"
            label-position="top"
            @submit.prevent>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false">
                <el-button
                    v-if="!models.length"
                    link
                    @click="load">
                    重新加载
                </el-button>
            </el-alert>
            <el-form-item
                label="生成模型"
                required>
                <el-select
                    v-model="key"
                    placeholder="选择已注册的模型"
                    filterable
                    :loading="loading">
                    <el-option
                        v-for="m in models"
                        :key="m.key"
                        :value="m.key"
                        :label="m.label + ' · V' + m.providerVersion" />
                </el-select>
            </el-form-item>
            <el-form-item
                label="生成要求"
                required>
                <el-input
                    v-model="instructions"
                    type="textarea"
                    :rows="3"
                    maxlength="1200"
                    show-word-limit
                    placeholder="例如，按评论内容判断情绪，预期输出为正向、中性或负向。覆盖一条反讽和一条普通好评，要求精确匹配。" />
            </el-form-item>
            <div class="ont-form-grid">
                <el-form-item
                    label="发送的列名"
                    required>
                    <el-select
                        v-model="shared"
                        multiple
                        filterable
                        placeholder="选择参与生成的列">
                        <el-option
                            v-for="column in columns"
                            :key="column"
                            :label="column"
                            :value="column" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="其中的预期结果列"
                    :required="metricCount > 0">
                    <el-select
                        v-model="expected"
                        multiple
                        filterable
                        placeholder="其余列视为输入">
                        <el-option
                            v-for="column in shared"
                            :key="column"
                            :label="column"
                            :value="column" />
                    </el-select>
                </el-form-item>
                <el-form-item label="测试用例数">
                    <el-input-number
                        v-model="caseCount"
                        :min="0"
                        :max="maxCases"
                        :precision="0" />
                </el-form-item>
                <el-form-item label="评估器数">
                    <el-input-number
                        v-model="metricCount"
                        :min="0"
                        :max="maxMetrics"
                        :precision="0" />
                </el-form-item>
            </div>
            <p class="ont-form-note">
                仅发送生成要求、所选列名和生成数量。已有用例值、目标配置和历史结果不会发送。可将数量设为
                0 跳过某一项。
            </p>
            <el-alert
                v-if="issue"
                type="warning"
                :title="issue"
                :closable="false" />
        </el-form>
        <template #footer>
            <el-button
                :disabled="sending"
                @click="emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="sending"
                :disabled="
                    !!issue || !chosen || !instructions.trim() || loading
                "
                @click="generate">
                <template #icon><ont-icon name="lucide:sparkles" /></template>
                确认发送并生成
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElOption,
    ElSelect,
} from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import type { Definition, Metric, TestCase } from './api'
import { suggest } from './suggestion-api'
import SuggestionReview from './suggestion-review.vue'
const { definition, columns, replacePlaceholder } = defineProps<{
    definition: Definition
    columns: string[]
    replacePlaceholder: boolean
}>()
const emit = defineEmits<{
    close: []
    apply: [cases: TestCase[], metrics: Metric[]]
}>()
const maxCases = Math.min(
    3,
    8 - definition.cases.length + Number(replacePlaceholder)
)
const maxMetrics = Math.min(2, 8 - definition.metrics.length)
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const proposal = shallowRef<Awaited<ReturnType<typeof suggest>>>()
const key = ref(''),
    instructions = ref(''),
    error = ref(''),
    loading = ref(false),
    sending = ref(false)
const chosen = computed(() => models.value.find((m) => m.key === key.value))
const shared = ref([...columns])
const expected = ref(
    Array.from(
        new Set(definition.metrics.map((m) => m.expectedColumn).filter(Boolean))
    )
)
if (!expected.value.length && columns.includes('expected'))
    expected.value = ['expected']
watch(shared, (values) => {
    expected.value = expected.value.filter((c) => values.includes(c))
})
const caseCount = ref(Math.min(2, maxCases)),
    metricCount = ref(Math.min(1, maxMetrics))
const issue = computed(() => {
    if (!shared.value.length) return '请选择允许发送的列。'
    if (
        !Number.isInteger(caseCount.value) ||
        !Number.isInteger(metricCount.value) ||
        caseCount.value + metricCount.value === 0
    )
        return '请设置至少一项生成数量。'
    if (metricCount.value && !expected.value.length)
        return '生成评估器需要选择预期结果列。'
    return ''
})
const controller = new AbortController()
onScopeDispose(() => controller.abort())
async function load() {
    if (loading.value) return
    loading.value = true
    error.value = ''
    try {
        const next = await fetchModels(controller.signal)
        if (controller.signal.aborted) return
        models.value = next
        if (!next.length) error.value = '当前没有可用的模型。'
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function generate() {
    if (
        sending.value ||
        loading.value ||
        !chosen.value ||
        issue.value ||
        !instructions.value.trim()
    )
        return
    const { providerId, providerVersion, model } = chosen.value
    sending.value = true
    error.value = ''
    try {
        const result = await suggest(
            {
                model: { providerId, providerVersion, model },
                instructions: instructions.value.trim(),
                columns: shared.value,
                expectedColumns: expected.value,
                caseCount: caseCount.value,
                metricCount: metricCount.value,
                confirmed: true,
            },
            controller.signal
        )
        if (!controller.signal.aborted) proposal.value = result
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        sending.value = false
    }
}
void load()
</script>
