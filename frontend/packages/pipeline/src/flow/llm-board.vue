<template>
    <section
        class="ont-llm"
        aria-label="Use LLM 配置">
        <node-board-header
            v-model="label"
            :kind="rule.kind"
            :editable
            :applying
            :disabled="!ready || previewing"
            :maxlength="512"
            @cancel="emit('cancel')"
            @apply="handleModelAction('apply')">
            <el-select
                v-model="input"
                :options="inputs"
                aria-label="上游节点"
                placeholder="选择上游节点"
                filterable
                :disabled="locked"
                @change="fields = []" />
        </node-board-header>
        <preview-splitter
            :expanded
            :visible="canReadSource && permitted">
            <main>
                <el-alert
                    v-if="!permitted"
                    type="info"
                    title="缺少使用已注册模型的权限。"
                    :closable="false" />
                <flow-load-error
                    v-if="modelError"
                    :message="modelError"
                    @retry="loadModels" />
                <el-alert
                    v-else-if="permitted && !modelLoading && !choices.length"
                    type="info"
                    title="暂无可用模型，请联系管理员在「系统管理 → LLM 提供商」中注册并启用。"
                    :closable="false" />
                <el-form
                    label-position="top"
                    :disabled="locked"
                    @submit.prevent>
                    <div>
                        <el-form-item
                            label="模型"
                            required>
                            <el-select
                                v-model="modelKey"
                                aria-label="模型"
                                placeholder="选择提供商和模型"
                                filterable
                                :loading="modelLoading">
                                <el-option
                                    v-if="modelKey && !selected"
                                    :value="modelKey"
                                    disabled
                                    :label="
                                        rule.llm?.model + ' · 请重新选择'
                                    " />
                                <el-option
                                    v-for="item in choices"
                                    :key="item.key"
                                    :value="item.key"
                                    :label="item.label" />
                            </el-select>
                        </el-form-item>
                        <el-form-item
                            label="输入字段"
                            required>
                            <el-select
                                v-model="fields"
                                aria-label="输入字段"
                                multiple
                                filterable
                                :multiple-limit="10"
                                :loading="columnLoading"
                                placeholder="选择发送给模型的列">
                                <field-options :fields="columns" />
                            </el-select>
                        </el-form-item>
                        <flow-load-error
                            v-if="columnError"
                            :message="columnError"
                            @retry="loadColumns" />
                        <el-form-item
                            label="结果列名"
                            required>
                            <el-input
                                v-model="target"
                                aria-label="结果列名"
                                maxlength="128"
                                placeholder="填写新的文本列名" />
                        </el-form-item>
                    </div>
                    <div>
                        <el-form-item label="提示词模板">
                            <el-select
                                aria-label="提示词模板"
                                :model-value="templateName"
                                :options="templates"
                                @change="useTemplate" />
                        </el-form-item>
                        <el-form-item
                            label="提示词"
                            required>
                            <el-input
                                v-model="prompt"
                                type="textarea"
                                :rows="6"
                                aria-label="提示词"
                                :maxlength="4000"
                                show-word-limit
                                placeholder="描述如何处理每行输入，指定期望的输出格式。" />
                        </el-form-item>
                        <p>
                            每行仅向模型发送所选字段的值和提示词。结果追加为文本列，部署后读取数据集时会重新调用模型。
                        </p>
                    </div>
                </el-form>
                <el-alert
                    v-if="error"
                    :title="error"
                    type="error"
                    :closable="false" />
            </main>
            <template #preview>
                <node-preview
                    v-model:expanded="expanded"
                    :title="label || 'Use LLM'"
                    :result
                    :executed
                    :can-run="canExecute"
                    :busy="applying"
                    :loading="previewing"
                    model-preview
                    @run="handleModelAction($event ? 'preview' : 'inspect')"
                    @cancel="cancelPreview" />
            </template>
        </preview-splitter>
    </section>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElAlert,
    ElInput,
    ElSelect,
    ElOption,
} from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { fetchModels, upstreamFields, type Rule, type Field } from './api'
import { inputOptions, problem } from './rules'
import { useFlowRequest } from './use-flow-request'
import {
    useNodeBoard,
    type NodeBoardEmits,
    type NodeBoardProps,
} from './use-node-board'
import type { PreviewAction } from './use-node-preview'
import NodeBoardHeader from './node-board-header.vue'
import NodePreview from './node-preview.vue'
import PreviewSplitter from './preview-splitter.vue'
import FieldOptions from './field-options.vue'
import FlowLoadError from './flow-load-error.vue'

const props = defineProps<NodeBoardProps>()
const emit = defineEmits<NodeBoardEmits>()
const { can } = usePermissions()
const permitted = computed(() => can('system:llm-provider:execute'))
const {
    blocked,
    error,
    applying,
    previewing,
    executed,
    result,
    clearPreview,
    cancelPreview,
    runBoard,
} = useNodeBoard(props, (rule) => emit('apply', rule))
const locked = computed(() => blocked.value || !permitted.value)
const expanded = ref(true)
const input = ref(props.rule.inputs[0] ?? '')
const inputs = computed(() => inputOptions(props.nodes, props.rule))
const label = ref(props.rule.label ?? '')
const fields = ref([...(props.rule.fields ?? [])])
const target = ref(props.rule.target ?? 'llm_result')
const prompt = ref(props.rule.llm?.prompt ?? '')
const templates = [
    { label: '自定义', value: '' },
    {
        label: '分类',
        value: '根据输入内容判断情感倾向。仅返回“正面”、“中性”或“负面”中的一项。',
    },
    {
        label: '摘要',
        value: '用一句简短的中文概括输入内容，保留关键事实，不添加推测。',
    },
    {
        label: '提取信息',
        value: '从输入内容提取涉及的机构名称，按出现顺序用逗号分隔。未提及则返回“未提及”。',
    },
    {
        label: '翻译',
        value: '将输入文本翻译成简体中文，保留数字、专有名称和原有格式。',
    },
]
const templateName = computed(() =>
    templates.some((t) => t.value === prompt.value) ? prompt.value : ''
)
function useTemplate(value: string) {
    prompt.value = value
}
type Model = Omit<NonNullable<Rule['llm']>, 'prompt'>
function key(model: Model) {
    return JSON.stringify([model.providerId, model.version, model.model])
}
const modelKey = ref(props.rule.llm ? key(props.rule.llm) : '')
const providers = ref<Awaited<ReturnType<typeof fetchModels>>>([])
const choices = computed(() =>
    providers.value.flatMap((p) =>
        p.models.map((name) => {
            const config = { providerId: p.id, version: p.version, model: name }
            return { label: p.name + ' / ' + name, key: key(config), config }
        })
    )
)
const selected = computed(
    () => choices.value.find((item) => item.key === modelKey.value)?.config
)
const {
    requestLatest: readModels,
    loading: modelLoading,
    error: modelError,
    cancel: cancelModels,
} = useFlowRequest()
async function loadModels() {
    providers.value = []
    if (!permitted.value) return cancelModels()
    const data = await readModels(fetchModels)
    if (data) providers.value = data
}
const columns = ref<Field[]>([])
const {
    requestLatest: readColumns,
    loading: columnLoading,
    error: columnError,
    cancel: cancelColumns,
} = useFlowRequest()
async function loadColumns() {
    columns.value = []
    if (!input.value || !props.canReadSource || !permitted.value)
        return cancelColumns()
    const data = await readColumns((signal) =>
        upstreamFields(props.nodes, input.value, signal)
    )
    if (data) {
        columns.value = data
        if (!data.length) columnError.value = '请先完成上游节点的配置。'
    }
}
watch(permitted, loadModels, { immediate: true })
watch([input, permitted, () => props.canReadSource], loadColumns, {
    immediate: true,
})
watch(
    [input, modelKey, fields, target, prompt, permitted, label],
    clearPreview,
    { deep: true }
)
const ready = computed(
    () =>
        !!selected.value &&
        !!input.value &&
        !columnLoading.value &&
        !!columns.value.length &&
        props.canReadSource &&
        permitted.value
)
function handleModelAction(action: PreviewAction) {
    const rule: Rule = {
        ...props.rule,
        label: label.value,
        inputs: input.value ? [input.value] : [],
        fields: fields.value,
        target: target.value.trim(),
        llm: selected.value
            ? { ...selected.value, prompt: prompt.value }
            : undefined,
    }
    const detail = problem(rule)
    if (detail || !ready.value) {
        error.value = detail || '请先检查模型和输入字段'
        return
    }
    if (
        fields.value.some((name) => !columns.value.some((f) => f.name === name))
    ) {
        error.value = '输入字段已失效，请重新选择'
        return
    }
    void runBoard(action, rule)
}
</script>
<style scoped>
.ont-llm {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
    overflow: auto;
    background: var(--el-bg-color);
}
main {
    height: 100%;
    box-sizing: border-box;
    overflow: auto;
    padding: 16px 24px;
    container-type: inline-size;
}
.el-form {
    display: grid;
    grid-template-columns: minmax(240px, 2fr) minmax(280px, 3fr);
    gap: 28px;
    max-width: 1120px;
    margin: 0 auto;
}
.el-alert {
    margin-bottom: 12px;
}
p {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    line-height: 1.6;
}
@container (max-width:620px) {
    .el-form {
        grid-template-columns: minmax(0, 1fr);
        gap: 0;
    }
}
</style>
