<template>
    <div
        v-if="allowed"
        class="ont-model-analysis">
        <el-button
            link
            type="primary"
            @click="open">
            <template #icon><ont-icon name="lucide:sparkles" /></template>
            使用模型分析
        </el-button>
        <section
            v-if="advice"
            aria-label="模型分析建议">
            <strong>模型建议 · {{ advice.model }}</strong>
            <small>仅根据本次失败指标生成，请结合执行链路核对。</small>
            <p>{{ advice.text }}</p>
        </section>
        <ont-management-dialog
            v-if="opened"
            title="分析失败原因"
            description="针对当前运行中的全部失败迭代生成只读建议。"
            save-text="确认发送并分析"
            :busy="sending"
            :save-disabled="loading || !chosen"
            @save="analyze"
            @close="close">
            <el-form
                label-position="top"
                @submit.prevent>
                <el-form-item
                    label="分析模型"
                    required>
                    <el-select
                        v-model="key"
                        placeholder="选择已注册的模型"
                        :loading="loading"
                        :disabled="sending"
                        filterable>
                        <el-option
                            v-for="m in models"
                            :key="m.key"
                            :value="m.key"
                            :label="m.label + ' · V' + m.providerVersion" />
                    </el-select>
                </el-form-item>
            </el-form>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    v-if="!models.length"
                    link
                    @click="open">
                    重新加载
                </el-button>
            </el-alert>
            <strong>外发范围</strong>
            <p>
                仅发送本次失败用例的序号、迭代、状态、错误码、通过项、未通过项、实测评分、耗时和模型调用次数。
            </p>
            <p>不会发送业务输入或输出原文。确认后将产生一次模型调用。</p>
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
} from 'element-plus'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import { analyzeFailures } from './eval-analysis-api'
const props = defineProps<{ agentId: string; logic?: boolean; runId: string }>()
const { can } = usePermissions()
const allowed = computed(
    () =>
        can('system:llm-provider:execute') &&
        can(props.logic ? 'aip:logic:execute' : 'aip:agent:execute')
)
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const key = ref(''),
    opened = ref(false),
    loading = ref(false),
    sending = ref(false),
    error = ref('')
const chosen = computed(() => models.value.find((m) => m.key === key.value))
const advice = shallowRef<{ model: string; text: string }>()
let active: AbortController | undefined
function close() {
    active?.abort()
    opened.value = false
    loading.value = false
    sending.value = false
}
watch(
    () => [props.agentId, props.logic, props.runId, allowed.value],
    () => {
        close()
        advice.value = undefined
    },
    { flush: 'sync' }
)
onScopeDispose(close)
async function open() {
    if (!allowed.value || sending.value) return
    active?.abort()
    const controller = (active = new AbortController())
    opened.value = true
    key.value = ''
    error.value = ''
    models.value = []
    loading.value = true
    try {
        const available = await fetchModels(controller.signal)
        if (controller.signal.aborted) return
        models.value = available
        if (!available.length) error.value = '当前没有可用的模型。'
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
async function analyze() {
    const model = chosen.value
    if (
        !opened.value ||
        !allowed.value ||
        !model ||
        sending.value ||
        loading.value
    )
        return
    const controller = (active = new AbortController())
    sending.value = true
    error.value = ''
    try {
        const body = {
            runId: props.runId,
            providerId: model.providerId,
            providerVersion: model.providerVersion,
            model: model.model,
            confirmed: true,
        } as const
        const text = await analyzeFailures(
            props.agentId,
            !!props.logic,
            body,
            controller.signal
        )
        if (controller.signal.aborted) return
        if (!text.trim()) {
            error.value = '模型没有返回分析建议。'
            return
        }
        advice.value = { model: model.label, text }
        opened.value = false
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) sending.value = false
    }
}
</script>
<style scoped>
.ont-model-analysis {
    margin: 8px 0 12px;
}
section {
    border: 1px solid var(--el-border-color-light);
    background: var(--el-fill-color-lighter);
    padding: 12px;
    border-radius: 6px;
    margin-top: 8px;
    overflow-wrap: anywhere;
}
p,
small {
    line-height: 1.65;
    white-space: pre-wrap;
}
small {
    display: block;
    color: var(--el-text-color-secondary);
}
section p {
    margin: 8px 0 0;
    max-height: 32vh;
    overflow: auto;
}
</style>
