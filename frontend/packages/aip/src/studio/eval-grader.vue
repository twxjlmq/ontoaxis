<template>
    <template v-if="judge">
        <el-form-item
            label="裁判模型"
            required>
            <el-select
                :model-value="selected?.key"
                :disabled="disabled || !can('system:llm-provider:execute')"
                placeholder="选择已注册模型"
                filterable
                @update:model-value="setModel">
                <el-option
                    v-for="m in models"
                    :key="m.key"
                    :value="m.key"
                    :label="m.label + ' · V' + m.providerVersion" />
            </el-select>
            <small v-if="item.grader && !selected">
                {{ item.grader.model }} · V{{ item.grader.version }}
            </small>
        </el-form-item>
        <template v-if="item.grader">
            <el-form-item
                label="裁判标准"
                required>
                <el-input
                    v-model="item.grader.rubric"
                    :disabled="disabled"
                    type="textarea"
                    :maxlength="2000"
                    placeholder="例如，回答包含明确的处理期限，且与参考答案一致。" />
            </el-form-item>
            <el-form-item label="裁判结果">
                <el-segmented
                    :model-value="
                        item.threshold == null ? '布尔值' : '数值评分'
                    "
                    :disabled="disabled"
                    :options="['布尔值', '数值评分']"
                    @change="
                        (v) =>
                            (item.threshold = v === '布尔值' ? undefined : 0.8)
                    " />
            </el-form-item>
            <el-form-item
                v-if="item.threshold != null"
                label="裁判评分下限"
                required>
                <el-input-number
                    :model-value="item.threshold"
                    :disabled="disabled"
                    :min="0"
                    :max="1"
                    :step="0.05"
                    :precision="3"
                    @update:model-value="(v) => (item.threshold = v ?? 0.8)" />
            </el-form-item>
        </template>
    </template>
    <template v-else>
        <el-form-item
            label="评估函数"
            required>
            <template v-if="item.grader">
                <span>
                    {{ definition?.name || item.grader.resourceId }} · V{{
                        item.grader.version
                    }}
                </span>
                <el-button
                    v-if="!disabled"
                    link
                    type="primary"
                    @click="reset">
                    更换函数
                </el-button>
            </template>
            <tool-picker
                v-else-if="!disabled && can('logic:function:read')"
                name="评估函数"
                :read="tools.fetchFunctions"
                :label="(r) => r.name + ' · V' + r.release"
                :disabled="(r) => !r.release"
                @update:model-value="(r) => r && choose(r.id, r.release)" />
            <small v-else>需要函数查看权限。</small>
        </el-form-item>
        <template v-if="item.grader?.bindings && definition">
            <el-form-item
                v-for="p in definition.inputs"
                :key="p.name"
                required
                :label="p.name + ' · ' + p.type">
                <el-select
                    v-model="item.grader.bindings[p.name]"
                    :disabled="disabled"
                    placeholder="选择输入来源">
                    <el-option
                        label="实际输出"
                        value="actual" />
                    <el-option
                        label="参考答案"
                        value="expected" />
                </el-select>
            </el-form-item>
            <template v-if="definition.outputType === 'NUMBER'">
                <el-form-item label="通过条件">
                    <el-select
                        v-model="item.grader.direction"
                        :disabled="disabled">
                        <el-option
                            label="大于或等于"
                            value="MIN" />
                        <el-option
                            label="小于或等于"
                            value="MAX" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="函数评分阈值"
                    required>
                    <el-input-number
                        :model-value="item.threshold"
                        :disabled="disabled"
                        @update:model-value="
                            (v) => (item.threshold = v ?? 0)
                        " />
                </el-form-item>
            </template>
            <small v-else>函数返回 true 时通过。</small>
        </template>
    </template>
    <el-alert
        v-if="error"
        :title="error"
        type="warning"
        :closable="false">
        <el-button
            link
            @click="retry++">
            重试
        </el-button>
    </el-alert>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import {
    ElSelect,
    ElOption,
    ElFormItem,
    ElAlert,
    ElSegmented,
    ElButton,
    ElInputNumber,
    ElInput,
} from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import { useTools, type Definition } from '../tools/bindings'
import ToolPicker from '../tools/tool-picker.vue'
import type { EvalCase, LogicCase } from './eval-api'
defineProps<{ disabled: boolean }>()
const item = defineModel<EvalCase | LogicCase>({ required: true })
const judge = computed(() => item.value.matchMode === 'JUDGE')
const { can } = usePermissions()
const tools = useTools()
const error = ref(''),
    retry = ref(0)
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const definition = shallowRef<Definition>()
const selected = computed(() =>
    models.value.find(
        (m) =>
            m.providerId === item.value.grader?.resourceId &&
            m.providerVersion === item.value.grader.version &&
            m.model === item.value.grader.model
    )
)
function setModel(key: string) {
    const model = models.value.find((m) => m.key === key)
    if (model)
        item.value.grader = {
            resourceId: model.providerId,
            version: model.providerVersion,
            model: model.model,
            rubric: item.value.grader?.rubric ?? '',
            direction: 'MIN',
        }
}
function reset() {
    delete item.value.grader
    item.value.threshold = undefined
}
function choose(resourceId: string, version: number) {
    item.value.grader = { resourceId, version, bindings: {}, direction: 'MIN' }
}
watch(
    [judge, () => (judge.value ? undefined : item.value.grader), retry],
    async (_, __, clean) => {
        const controller = new AbortController()
        clean(() => controller.abort())
        const { signal } = controller
        error.value = ''
        definition.value = undefined
        try {
            if (judge.value) {
                if (can('system:llm-provider:execute')) {
                    const data = await fetchModels(signal)
                    if (!signal.aborted) models.value = data
                }
                return
            }
            const grader = item.value.grader
            if (!grader || !can('logic:function:read')) return
            const { definition: d } = await tools.fetchFunction(
                grader.resourceId,
                grader.version,
                signal
            )
            if (signal.aborted) return
            if (
                !['BOOLEAN', 'NUMBER'].includes(d.outputType) ||
                !d.inputs.length ||
                d.inputs.some(
                    (i) =>
                        !['NUMBER', 'DATE', 'BOOLEAN', 'STRING'].includes(
                            i.type
                        )
                )
            ) {
                error.value =
                    '请选择返回布尔值或数值、且有标量参数的已发布函数。'
                return
            }
            definition.value = d
            if (grader.bindings && !Object.keys(grader.bindings).length) {
                grader.bindings = Object.fromEntries(
                    d.inputs.map((i, k) => [
                        i.name,
                        k === 0 ? 'actual' : 'expected',
                    ])
                )
                item.value.threshold = d.outputType === 'NUMBER' ? 0 : undefined
            }
        } catch (e) {
            if (!signal.aborted) error.value = failureMessage(e)
        }
    },
    { immediate: true }
)
</script>
