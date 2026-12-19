<template>
    <ont-management-dialog
        title="运行配置"
        description="测试不同模型和指令时，保留原函数版本、输入及其他步骤。"
        width="min(94vw,800px)"
        save-text="应用配置"
        :save-disabled="enabled && !!issue"
        @save="apply"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item label="实验">
                <el-switch
                    v-model="enabled"
                    aria-label="启用实验"
                    active-text="组合测试模型与提示词" />
            </el-form-item>
            <template v-if="enabled">
                <el-form-item
                    label="实验名称"
                    required>
                    <el-input
                        v-model="name"
                        maxlength="50"
                        placeholder="例如，比较摘要质量" />
                </el-form-item>
                <el-alert
                    v-if="error"
                    type="error"
                    :title="error"
                    :closable="false">
                    <el-button
                        link
                        @click="load">
                        重试
                    </el-button>
                </el-alert>
                <el-card
                    v-for="(layer, index) in layers"
                    :key="layer.key"
                    shadow="never"
                    class="ont-parameter">
                    <template #header>
                        <header>
                            <strong>实验参数 · {{ index + 1 }}</strong>
                            <el-button
                                v-if="layers.length > 1"
                                link
                                type="danger"
                                @click="layers.splice(index, 1)">
                                移除步骤
                            </el-button>
                        </header>
                    </template>
                    <div class="ont-grid">
                        <el-form-item
                            label="模型步骤"
                            required>
                            <el-select
                                v-model="layer.block"
                                placeholder="选择使用模型的步骤"
                                @change="defaults(layer)">
                                <el-option
                                    v-for="b in blocks"
                                    :key="b.name"
                                    :label="b.name"
                                    :value="b.name"
                                    :disabled="
                                        b.name !== layer.block &&
                                        layers.some((l) => l.block === b.name)
                                    " />
                            </el-select>
                        </el-form-item>
                        <el-form-item
                            label="已注册模型"
                            required>
                            <el-select
                                v-model="layer.selected"
                                :loading="loading"
                                multiple
                                filterable
                                :multiple-limit="6"
                                placeholder="选择一个或多个模型">
                                <el-option
                                    v-for="m in choices"
                                    :key="m.key"
                                    :value="m.key"
                                    :label="
                                        m.label + ' · V' + m.providerVersion
                                    " />
                            </el-select>
                        </el-form-item>
                    </div>
                    <div
                        v-for="(prompt, i) in layer.prompts"
                        :key="prompt.key"
                        class="ont-prompt">
                        <el-form-item
                            :label="'提示词 ' + (i + 1)"
                            required>
                            <el-input
                                v-model="prompt.value"
                                :maxlength="4000"
                                type="textarea"
                                :rows="2"
                                placeholder="输入该步骤的完整模型指令" />
                        </el-form-item>
                        <el-button
                            :disabled="layer.prompts.length === 1"
                            text
                            :aria-label="'移除提示词 ' + (i + 1)"
                            @click="layer.prompts.splice(i, 1)">
                            <ont-icon name="lucide:trash-2" />
                        </el-button>
                    </div>
                    <el-button
                        :disabled="layer.prompts.length >= 6"
                        @click="layer.prompts.push(field(''))">
                        添加提示词
                    </el-button>
                </el-card>
                <el-button
                    v-if="blocks.length > 1"
                    :disabled="!nextBlock || layers.length >= 4"
                    @click="nextBlock && layers.push(create(nextBlock))">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    添加模型步骤
                </el-button>
                <p>
                    {{ totalRuns(plan) }} 组组合 × {{ count }} 条用例 ×
                    {{ iterations }} 次迭代，共
                    {{ totalRuns(plan) * count * iterations }} 次执行。
                </p>
                <el-alert
                    v-if="issue"
                    :title="issue"
                    :closable="false"
                    type="warning" />
                <details v-else>
                    <summary>预览全部组合</summary>
                    <experiment-preview :plan="plan" />
                </details>
            </template>
        </el-form>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElAlert,
    ElButton,
    ElCard,
    ElInput,
    ElOption,
    ElSelect,
    ElSwitch,
} from 'element-plus'
import { OntManagementDialog, OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import { totalRuns, type Plan } from './eval-api'
import type { Block } from './api'
import ExperimentPreview from './experiment-preview.vue'
const { value, blocks, count, iterations } = defineProps<{
    value?: Plan
    blocks: Block[]
    count: number
    iterations: number
}>()
const emit = defineEmits<{ close: []; apply: [value?: Plan] }>()
const enabled = ref(!!value),
    name = ref(value?.name ?? '')
const choices = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const loading = ref(false),
    error = ref('')
const controller = new AbortController()
type Dimension = NonNullable<Plan['layers']>[number]
let key = 0
const field = (value: string) => ({ key: key++, value })
function create(block: Block, initial?: Dimension) {
    return {
        key: key++,
        block: block.name,
        selected: initial
            ? initial.models.map((m) =>
                  JSON.stringify([m.providerId, m.providerVersion, m.model])
              )
            : [JSON.stringify([block.resourceId, block.version, block.model])],
        prompts: (initial?.prompts ?? [block.prompt]).map(field),
    }
}
const layers = ref(
    value
        ? [value, ...(value.layers ?? [])].map((p) =>
              create(blocks.find((b) => b.name === p.block) ?? blocks[0], p)
          )
        : [create(blocks[0])]
)
const nextBlock = computed(() =>
    blocks.find((b) => !layers.value.some((l) => l.block === b.name))
)
function defaults(layer: ReturnType<typeof create>) {
    const target = blocks.find((b) => b.name === layer.block)
    if (!target) return
    const next = create(target)
    layer.selected = next.selected
    layer.prompts = next.prompts
}
async function load() {
    loading.value = true
    error.value = ''
    try {
        choices.value = await fetchModels(controller.signal)
        for (const layer of layers.value)
            layer.selected = layer.selected.filter((k) =>
                choices.value.some((m) => m.key === k)
            )
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
const plan = computed<Plan>(() => {
    const [first, ...rest] = layers.value.map((layer): Dimension => ({
        block: layer.block,
        models: layer.selected.flatMap((key) => {
            const match = choices.value.find((item) => item.key === key)
            if (!match) return []
            const { providerId, providerVersion, model } = match
            return [{ providerId, providerVersion, model }]
        }),
        prompts: layer.prompts.map((p) => p.value),
    }))
    return {
        name: name.value.trim(),
        ...first,
        ...(rest.length ? { layers: rest } : {}),
    }
})
const issue = computed(() => {
    const p = plan.value
    if (!p.name) return '请填写实验名称。'
    for (const dimension of [p, ...(p.layers ?? [])]) {
        if (!dimension.models.length) return '请为每个步骤选择已注册的模型。'
        if (
            dimension.prompts.some((s) => !s.trim()) ||
            new Set(dimension.prompts.map((s) => s.trim())).size !==
                dimension.prompts.length
        )
            return '每条提示词均须填写，同一步骤不能重复。'
    }
    const total = totalRuns(p)
    if (total < 2 || total > 6) return '每次实验支持 2 至 6 组组合。'
    if (total * count * iterations > 24)
        return '最多执行 24 次，请减少组合、用例或迭代次数。'
    return ''
})
function apply() {
    if (!enabled.value) emit('apply')
    else if (!issue.value) emit('apply', plan.value)
}
void load()
onScopeDispose(() => controller.abort())
</script>
<style scoped>
.ont-parameter {
    margin-bottom: 14px;
    --el-card-padding: 12px;
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.ont-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
}
.ont-prompt {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-prompt .el-form-item {
    flex: 1;
    min-width: 0;
}
summary {
    cursor: pointer;
    color: var(--el-color-primary);
}
@media (max-width: 650px) {
    .ont-grid {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
