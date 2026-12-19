<template>
    <el-form
        label-position="top"
        size="small"
        :disabled="disabled"
        @submit.prevent>
        <template v-if="block.kind === 'LLM'">
            <el-form-item
                label="模型"
                required>
                <el-select
                    :model-value="selected?.key"
                    filterable
                    placeholder="选择可用模型"
                    @update:model-value="setModel">
                    <el-option
                        v-for="m in models"
                        :key="m.key"
                        :label="m.label"
                        :value="m.key" />
                </el-select>
                <small v-if="!selected && block.model">
                    {{ block.model }} · V{{ block.version }}
                    当前不可用，请重新选择。
                </small>
            </el-form-item>
            <el-form-item
                label="系统指令"
                required>
                <el-input
                    v-model="block.prompt"
                    type="textarea"
                    :rows="4"
                    maxlength="4000"
                    placeholder="说明任务、限制和输出格式" />
            </el-form-item>
            <el-form-item label="允许发送的变量">
                <el-select
                    :model-value="Object.keys(block.bindings)"
                    multiple
                    filterable
                    clearable
                    placeholder="留空仅发送系统指令"
                    @update:model-value="share">
                    <el-option
                        v-for="item in available"
                        :key="item"
                        :label="item"
                        :value="item" />
                </el-select>
            </el-form-item>
        </template>
        <el-form-item
            v-else-if="block.kind === 'VARIABLE'"
            label="文本常量">
            <el-input
                v-model="block.prompt"
                type="textarea"
                maxlength="4000"
                placeholder="输入固定文本" />
        </el-form-item>
        <template v-else-if="block.kind === 'CONDITION'">
            <el-form-item label="比较文本">
                <el-input
                    v-model="block.prompt"
                    maxlength="4000"
                    placeholder="与所选变量比较的固定文本" />
            </el-form-item>
            <small>
                比较文本是否相等。两个候选值都来自已执行的步骤或输入。
            </small>
        </template>
        <template v-else>
            <template v-if="block.resourceId">
                <div class="ont-resource">
                    <strong>
                        {{ loading ? '正在核对版本…' : title || '资源不可用' }}
                        · V{{ block.version }}
                    </strong>
                    <el-button
                        v-if="!disabled"
                        link
                        type="primary"
                        @click="choose('', 0)">
                        更换
                    </el-button>
                </div>
            </template>
            <template v-else-if="!disabled">
                <tool-picker
                    v-if="block.kind === 'WIKI'"
                    name="知识"
                    :read="fetchSources"
                    :label="(r) => r.title + ' · V' + r.release"
                    @update:model-value="(r) => r && choose(r.id, r.release)" />
                <tool-picker
                    v-else-if="block.kind === 'FUNCTION'"
                    name="只读函数"
                    :read="tools.fetchFunctions"
                    :label="(r) => r.name + ' · V' + r.release"
                    :disabled="(r) => !r.release"
                    @update:model-value="(r) => r && choose(r.id, r.release)" />
                <tool-picker
                    v-else-if="block.kind === 'ACTION'"
                    name="动作类型"
                    :read="tools.fetchActions"
                    :label="
                        (r) =>
                            r.definition.name +
                            ' · ' +
                            r.typeName +
                            ' · V' +
                            r.version
                    "
                    :disabled="(r) => r.definition.status === 'DEPRECATED'"
                    @update:model-value="(r) => r && choose(r.id, r.version)" />
                <tool-picker
                    v-else-if="block.kind === 'OBJECT_READ'"
                    name="对象类型"
                    :read="tools.listTypes"
                    :size="50"
                    :label="(r) => r.name + ' · V' + r.publishedVersion"
                    :disabled="(r) => !r.publishedVersion"
                    @update:model-value="
                        (r) => r && choose(r.id, r.publishedVersion)
                    " />
                <tool-picker
                    v-else
                    name="已发布助手"
                    :read="agents"
                    :label="(r) => r.name + ' · V' + r.release"
                    @update:model-value="(r) => r && choose(r.id, r.release)" />
            </template>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false">
                <el-button
                    link
                    @click="attempt++">
                    重新读取
                </el-button>
            </el-alert>
        </template>
        <small v-if="action">
            {{ effects[action.definition.effect] }} · {{ action.typeName }}。
            引用前序动作结果时自动使用场景中的版本。
            {{
                action.definition.reviewer
                    ? '该动作需要审批，仅可在此预览。'
                    : ''
            }}
        </small>
        <el-form-item
            v-if="block.kind === 'OBJECT_READ' && properties.length"
            label="读取属性"
            required>
            <el-select
                v-model="block.prompt"
                aria-label="读取属性"
                placeholder="选择已发布的可见属性"
                filterable>
                <el-option
                    v-for="p in properties"
                    :key="p.code"
                    :value="p.code"
                    :label="p.name + ' · ' + p.code" />
            </el-select>
        </el-form-item>
        <small v-if="setInputs.length">
            对象集合使用固定版本的查询条件。集合计数和聚合会包含前序动作产生的模拟变更。
        </small>
        <el-form-item
            v-for="param in setInputs"
            :key="param.name"
            :label="param.name + ' · 对象集合'"
            required>
            <component
                v-if="canReadSets"
                :is="tools.SavedSetPicker"
                :key="block.resourceId + ':' + block.version + ':' + param.name"
                :type-id="param.typeId"
                :initial-id="block.sets?.[param.name]?.id"
                :initial-version="block.sets?.[param.name]?.version"
                @pending="setIssues.set(param.name, '正在核对集合。')"
                @error="
                    setIssues.set(param.name, '请重新选择有效的集合及版本。')
                "
                @picked="(set?: SavedSet) => pickSet(param.name, set)" />
            <small v-else>缺少对象或集合读取权限。</small>
        </el-form-item>
        <el-form-item
            v-for="param in visibleParameters"
            :key="param.name"
            :label="param.label"
            :required="param.required">
            <el-select
                :model-value="
                    Object.hasOwn(block.bindings, param.name)
                        ? block.bindings[param.name]
                        : undefined
                "
                clearable
                filterable
                :aria-label="param.label"
                placeholder="选择函数输入或之前的步骤"
                @update:model-value="(v) => bind(param.name, v)">
                <el-option
                    v-for="item in available"
                    :key="item"
                    :value="item"
                    :label="item" />
            </el-select>
        </el-form-item>
        <el-alert
            v-if="invalid"
            type="warning"
            :title="invalid"
            :closable="false" />
    </el-form>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElButton,
    ElAlert,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { usePermissions } from '@ontoaxis/ui'
import { useTools, type Action, type SavedSet } from '../tools/bindings'
import ToolPicker from '../tools/tool-picker.vue'
import { listAgents, readPublished, readSource } from '../studio/api'
import { functionStatus } from '../studio/run-api'
import { fetchSources, type fetchModels } from '../chat/api'
import { conditionKeys, type ResourceStatus } from './rules'
import { effects, type Block } from './api'
import { actionParameters, readObjectFields, type Parameter } from './ontology'
const props = defineProps<{
    models: Awaited<ReturnType<typeof fetchModels>>
    disabled: boolean
    available: string[]
    previousActions: string[]
}>()
const block = defineModel<Block>({ required: true })
const emit = defineEmits<{
    status: [name: string, state: ResourceStatus]
}>()
const tools = useTools()
const { can } = usePermissions()
const canReadSets = computed(
    () =>
        can('object:set:read') &&
        can('object:type:read') &&
        can('object:instance:read')
)
const setInputs = ref<{ name: string; typeId: string }[]>([])
const setIssues = ref(new Map<string, string>())
const setNames = ref(new Map<string, string>())
function pickSet(name: string, set?: SavedSet) {
    if (!setInputs.value.some((i) => i.name === name)) return
    setIssues.value.delete(name)
    if (set) setNames.value.set(name, set.summary.name)
    else setNames.value.delete(name)
    if (props.disabled) return
    const current = block.value.sets?.[name]
    if (!set) {
        if (current) delete block.value.sets?.[name]
    } else if (
        current?.id !== set.summary.id ||
        current?.version !== set.summary.version
    ) {
        block.value.sets = {
            ...block.value.sets,
            [name]: { id: set.summary.id, version: set.summary.version },
        }
    }
}
const selected = computed(() =>
    props.models.find(
        (m) =>
            m.providerId === block.value.resourceId &&
            m.providerVersion === block.value.version &&
            m.model === block.value.model
    )
)
function setModel(key: string) {
    const m = props.models.find((x) => x.key === key)
    if (m)
        Object.assign(block.value, {
            model: m.model,
            version: m.providerVersion,
            resourceId: m.providerId,
        })
}
function share(names: string[]) {
    block.value.bindings = Object.fromEntries(names.map((n) => [n, n]))
}
function bind(name: string, value?: string) {
    if (!value) delete block.value.bindings[name]
    else block.value.bindings = { ...block.value.bindings, [name]: value }
    if (value && props.previousActions.includes(value)) {
        const version = parameters.value.find((p) => p.versionOf === name)
        if (version) delete block.value.bindings[version.name]
    }
}
function choose(id: string, version: number) {
    delete block.value.sets
    Object.assign(block.value, {
        resourceId: id,
        version,
        bindings: {},
        prompt: '',
    })
}
function agents(q: string, page: number, signal: AbortSignal) {
    return listAgents(q, false, page, signal, '', true)
}
const error = ref(''),
    title = ref(''),
    loading = ref(false),
    attempt = ref(0),
    parameters = ref<Parameter[]>([]),
    action = ref<Action>(),
    properties = ref<{ name: string; code: string }[]>([])
const visibleParameters = computed(() =>
    parameters.value.filter(
        (p) =>
            !p.versionOf ||
            !props.previousActions.includes(block.value.bindings[p.versionOf])
    )
)
const invalid = computed(() => {
    const b = block.value
    if (loading.value || error.value) return ''
    if (setInputs.value.length && !canReadSets.value)
        return '需要对象及集合读取权限。'
    for (const input of setInputs.value) {
        const issue = setIssues.value.get(input.name)
        if (issue) return issue
        if (!b.sets || !Object.hasOwn(b.sets, input.name))
            return '请绑定对象集合及版本。'
    }
    if (
        Object.keys(b.sets ?? {}).some(
            (name) => !setInputs.value.some((i) => i.name === name)
        )
    )
        return '集合参数已变化，请重新选择函数。'
    if (b.kind === 'LLM' && !selected.value && b.model)
        return '模型版本不可用。'
    if (
        b.kind === 'OBJECT_READ' &&
        b.resourceId &&
        !properties.value.some((f) => f.code === b.prompt)
    )
        return '请选择可读取的属性。'
    if (
        visibleParameters.value.some(
            (p) => p.required && !Object.hasOwn(b.bindings, p.name)
        )
    )
        return '请补全必填参数。'
    if (
        b.kind !== 'LLM' &&
        Object.keys(b.bindings).some(
            (k) => !visibleParameters.value.some((p) => p.name === k)
        )
    )
        return '参数签名已变化，请重新选择资源。'
    return ''
})
watch(
    [
        () => block.value.resourceId,
        () => block.value.version,
        () => block.value.kind,
        attempt,
    ],
    async (_, __, cleanup) => {
        const { kind, resourceId: id, version } = block.value
        loading.value = false
        title.value = error.value = ''
        parameters.value = []
        setInputs.value = []
        setIssues.value.clear()
        setNames.value.clear()
        action.value = undefined
        properties.value = []
        if (kind === 'CONDITION') {
            parameters.value = Object.entries(conditionKeys).map(
                ([name, label]) => ({ name, label, required: true })
            )
            return
        }
        if (!id || kind === 'LLM' || kind === 'VARIABLE') return
        const controller = new AbortController(),
            signal = controller.signal
        cleanup(() => controller.abort())
        loading.value = true
        try {
            if (kind === 'ACTION') {
                const current = await tools.fetchAction(id, 0, signal)
                if (signal.aborted) return
                if (
                    current.id !== id ||
                    current.version !== version ||
                    current.definition.status === 'DEPRECATED'
                ) {
                    error.value = '动作版本不可用，请重新选择动作。'
                    return
                }
                action.value = current
                title.value = current.definition.name
                parameters.value = actionParameters(current)
            } else if (kind === 'OBJECT_READ') {
                const model = await readObjectFields(tools, id, version, signal)
                if (signal.aborted) return
                if (!model?.properties.length) {
                    error.value =
                        '对象类型版本已变更或没有可见属性，请重新选择。'
                    return
                }
                title.value = model.title
                properties.value = model.properties
                parameters.value = [
                    { name: '$objectId', label: '对象标识', required: true },
                ]
            } else if (kind === 'WIKI') {
                const caption = await readSource(
                    { id, release: version },
                    signal
                )
                if (!signal.aborted) title.value = caption
            } else if (kind === 'FUNCTION') {
                const detail = await tools.fetchFunction(id, version, signal)
                if (signal.aborted) return
                title.value = detail.definition.name
                if (
                    detail.definition.inputs.some(
                        (i) =>
                            ![
                                'STRING',
                                'NUMBER',
                                'BOOLEAN',
                                'DATE',
                                'OBJECT_SET',
                            ].includes(i.type) ||
                            (i.type === 'OBJECT_SET' && !i.typeId)
                    )
                ) {
                    error.value =
                        '请选择仅含标量和已指定类型的对象集合参数的函数。'
                    return
                }
                setInputs.value = detail.definition.inputs.flatMap((i) =>
                    i.type === 'OBJECT_SET' && i.typeId
                        ? [{ name: i.name, typeId: i.typeId }]
                        : []
                )
                parameters.value = detail.definition.inputs
                    .filter((i) => i.type !== 'OBJECT_SET')
                    .map((i) => ({
                        name: i.name,
                        label: i.name + ' · ' + i.type,
                        required: true,
                    }))
            } else {
                const [agent, config] = await Promise.all([
                    readPublished(id, version, signal),
                    functionStatus(id, version, signal),
                ])
                if (signal.aborted) return
                title.value =
                    agent.name +
                    ' · ' +
                    agent.model +
                    ' · ' +
                    agent.references.length +
                    ' 条知识 · ' +
                    agent.tools.length +
                    ' 个工具'
                if (!config.enabled) {
                    error.value = '该发布版尚未启用函数调用。'
                    return
                }
                parameters.value = [
                    { name: 'question', label: '问题', required: true },
                    ...config.inputs
                        .filter((n) => n !== 'question')
                        .map((name) => ({
                            name,
                            label: name,
                            required: false,
                        })),
                ]
            }
        } catch (e) {
            if (!signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
watch(
    () =>
        [
            block.value.name,
            loading.value ? '正在核对资源。' : error.value || invalid.value,
            selected.value?.label || title.value,
            setIssues.value.size > 0,
        ] as const,
    ([name, issue, caption, unresolvedSet]) =>
        emit('status', name, {
            issue,
            title: caption,
            setNames: setNames.value,
            unresolvedSet,
        }),
    { immediate: true }
)
</script>
<style scoped>
.ont-resource {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
    overflow-wrap: anywhere;
}
small {
    color: var(--el-text-color-secondary);
    display: block;
    line-height: 1.6;
    margin-bottom: 8px;
}
</style>
