<template>
    <grader-review
        v-if="proposal"
        :initial="proposal"
        :designer="designer"
        @close="emit('close')"
        @back="proposal = undefined"
        @bind="(summary, output) => emit('bind', summary, output)" />
    <ont-management-dialog
        v-else
        title="AI 生成评估函数"
        width="min(94vw,680px)"
        description="用 Logic 计算步骤比较实际输出和参考答案。生成后可检查步骤及单元测试。"
        :busy="sending"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="sending"
            @submit.prevent>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    v-if="!models.length"
                    link
                    :loading="loading"
                    @click="load">
                    重新加载
                </el-button>
            </el-alert>
            <el-form-item
                label="生成模型"
                required>
                <el-select
                    v-model="key"
                    filterable
                    :loading="loading"
                    placeholder="选择已注册的模型">
                    <el-option
                        v-for="m in models"
                        :key="m.key"
                        :value="m.key"
                        :label="m.label + ' · V' + m.providerVersion" />
                </el-select>
            </el-form-item>
            <el-form-item
                label="评估要求"
                required>
                <el-input
                    v-model="instructions"
                    type="textarea"
                    :rows="4"
                    maxlength="1200"
                    show-word-limit
                    placeholder="例如，忽略首尾空格与大小写，判断实际输出与参考答案是否一致。" />
            </el-form-item>
            <div class="ont-signature">
                <el-form-item label="实际输出与参考答案">
                    <el-segmented
                        v-model="inputType"
                        :options="[
                            { label: '文本', value: 'STRING' },
                            { label: '数字', value: 'NUMBER' },
                        ]" />
                </el-form-item>
                <el-form-item label="函数返回值">
                    <el-segmented
                        v-model="outputType"
                        :options="[
                            { label: '布尔值', value: 'BOOLEAN' },
                            { label: '数值评分', value: 'NUMBER' },
                        ]" />
                </el-form-item>
            </div>
            <p class="ont-form-note">
                仅发送评估要求和输入、输出类型。已有用例和历史结果不会发送。请勿填写凭据或敏感业务数据。
            </p>
        </el-form>
        <template #footer>
            <el-button
                :disabled="sending"
                @click="emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :disabled="!chosen || !instructions.trim() || loading"
                :loading="sending"
                @click="generate">
                <template #icon><ont-icon name="lucide:sparkles" /></template>
                确认发送并生成
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElSegmented,
} from 'element-plus'
import { OntManagementDialog, OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import type {
    GraderDesigner,
    Definition,
    FunctionSummary,
} from '../tools/bindings'
import { suggestFunction } from './suggestion-api'
import GraderReview from './grader-review.vue'

const { designer } = defineProps<{ designer: GraderDesigner }>()
const emit = defineEmits<{
    close: []
    bind: [summary: FunctionSummary, output: Definition['outputType']]
}>()
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const loading = ref(false),
    sending = ref(false),
    error = ref(''),
    key = ref(''),
    instructions = ref('')
const chosen = computed(() =>
    models.value.find((item) => item.key === key.value)
)
const inputType = ref<'STRING' | 'NUMBER'>('STRING')
const outputType = ref<'BOOLEAN' | 'NUMBER'>('BOOLEAN')
const proposal = shallowRef<Definition>()
const controller = new AbortController()
onScopeDispose(() => controller.abort())
async function load() {
    if (loading.value) return
    error.value = ''
    loading.value = true
    try {
        const result = await fetchModels(controller.signal)
        if (controller.signal.aborted) return
        models.value = result
        if (!result.length) error.value = '当前没有可用的模型。'
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function generate() {
    if (
        !chosen.value ||
        !instructions.value.trim() ||
        loading.value ||
        sending.value
    )
        return
    const { providerId, providerVersion, model } = chosen.value
    sending.value = true
    error.value = ''
    try {
        const definition = await suggestFunction(
            {
                model: { providerId, providerVersion, model },
                instructions: instructions.value.trim(),
                inputType: inputType.value,
                outputType: outputType.value,
                confirmed: true,
            },
            controller.signal,
            designer.parseDefinition
        )
        if (!controller.signal.aborted) proposal.value = definition
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        sending.value = false
    }
}
void load()
</script>
<style scoped>
.ont-signature {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
    gap: 0 16px;
}
</style>
