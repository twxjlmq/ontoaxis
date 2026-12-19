<template>
    <el-form-item
        label="组件名称"
        required>
        <el-input
            v-model="widget.name"
            maxlength="100"
            placeholder="输入组件名称" />
    </el-form-item>
    <el-form-item
        v-if="widget.kind === 'TEXT'"
        label="文本内容">
        <el-input
            type="textarea"
            :rows="6"
            v-model="displayText"
            maxlength="8192"
            placeholder="输入要展示的文本" />
        <el-select
            v-if="texts.length"
            class="ont-insert"
            filterable
            aria-label="插入变量"
            placeholder="插入变量"
            :model-value="undefined"
            @change="insertVariable">
            <el-option
                v-for="v in texts"
                :key="v.id"
                :value="v.id"
                :label="v.name" />
        </el-select>
    </el-form-item>
    <agent-settings
        v-else-if="widget.kind === 'AGENT'"
        :key="widget.id"
        v-model="widget"
        :definition="definition" />
    <control-settings
        v-else-if="controlType(widget.kind)"
        v-model="widget"
        :definition="definition"
        @create="emit('create')" />
    <button-settings
        v-else-if="widget.kind === 'BUTTON_GROUP'"
        v-model="widget"
        :definition="definition" />
    <template v-else-if="widget.kind !== 'BUTTON'">
        <el-form-item
            v-if="widget.kind !== 'XY' && widget.kind !== 'FUNCTION'"
            label="对象集合"
            required>
            <source-picker
                :source="widget.source"
                :sets="sets"
                :allow-create="variables.length < 50"
                @change="setSource(widget, $event)"
                @create="emit('create')" />
        </el-form-item>
        <el-form-item
            v-if="widget.kind === 'OBJECT_SELECTOR'"
            label="输出对象集合"
            required>
            <el-select
                :model-value="
                    outputs.some((v) => v.id === widget.selection)
                        ? widget.selection
                        : undefined
                "
                @update:model-value="widget.selection = $event"
                filterable
                placeholder="选择接收选中对象的集合"
                no-data-text="需要另一个同类型的基础对象集合">
                <el-option
                    v-for="v in outputs"
                    :key="v.id"
                    :value="v.id"
                    :label="v.name" />
            </el-select>
            <el-button
                v-if="widget.source && variables.length < 50"
                link
                type="primary"
                @click="emit('createSelection')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建输出集合
            </el-button>
        </el-form-item>
        <analysis-settings
            :definition="definition"
            v-if="['PIVOT', 'XY', 'PIE'].includes(widget.kind)"
            v-model="widget"
            :fields="fields"
            :loading="source?.loading"
            @add-set="emit('addSet', $event)"
            @create="emit('create')" />
        <el-alert
            v-if="source?.error"
            type="error"
            :title="source.error"
            :closable="false">
            <el-button
                text
                @click="source.load()">
                重新加载
            </el-button>
        </el-alert>
        <template
            v-if="
                widget.source &&
                [
                    'TABLE',
                    'LIST',
                    'OBJECT_PICKER',
                    'OBJECT_SELECTOR',
                    'FILTER',
                    'DETAIL',
                    'CHART',
                ].includes(widget.kind)
            ">
            <el-form-item
                v-if="widget.kind === 'CHART'"
                label="分组属性"
                required>
                <el-select
                    v-model="widget.fields[0]"
                    :loading="source?.loading"
                    @add-set="emit('addSet', $event)"
                    filterable
                    placeholder="选择分组属性">
                    <el-option
                        v-for="field in fields"
                        :key="field.code"
                        :label="field.name"
                        :value="field.code" />
                </el-select>
            </el-form-item>
            <el-form-item
                v-else
                :label="widget.kind === 'FILTER' ? '筛选属性' : '显示属性'">
                <el-select
                    v-model="widget.fields"
                    :loading="source?.loading"
                    @add-set="emit('addSet', $event)"
                    multiple
                    filterable
                    clearable
                    collapse-tags
                    :multiple-limit="100"
                    placeholder="默认全部可见属性">
                    <el-option
                        v-for="field in fields"
                        :key="field.code"
                        :label="field.name"
                        :value="field.code" />
                </el-select>
                <el-button
                    v-if="fields.length <= 100"
                    type="primary"
                    link
                    @click="widget.fields = fields.map((f) => f.code)">
                    添加全部属性
                </el-button>
                <div
                    class="ont-field"
                    v-for="(code, i) in widget.fields"
                    :key="code">
                    <span>
                        {{
                            fields.find((f) => f.code === code)?.name ||
                            '属性不可用'
                        }}
                    </span>
                    <el-button
                        text
                        aria-label="属性上移"
                        :disabled="i === 0"
                        @click="move(widget.fields, code, -1)">
                        <ont-icon name="lucide:arrow-up" />
                    </el-button>
                    <el-button
                        text
                        aria-label="属性下移"
                        :disabled="i === widget.fields.length - 1"
                        @click="move(widget.fields, code, 1)">
                        <ont-icon name="lucide:arrow-down" />
                    </el-button>
                    <el-button
                        text
                        aria-label="移除属性"
                        @click="widget.fields.splice(i, 1)">
                        <ont-icon name="lucide:x" />
                    </el-button>
                </div>
            </el-form-item>
        </template>
        <template v-if="widget.kind === 'ACTION'">
            <el-form-item
                label="动作类型"
                required>
                <resource-select
                    :kind="widget.kind"
                    :key="widget.kind + widget.source"
                    :type-id="source?.typeId"
                    label="动作类型"
                    :disabled="widget.kind === 'ACTION' && !source"
                    :selected="widget.refId"
                    :selected-version="widget.version"
                    :current="
                        resource
                            ? resource.name + ' · V' + widget.version
                            : error
                              ? '资源不可用'
                              : ''
                    "
                    @choose="choose" />
            </el-form-item>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    text
                    @click="refresh">
                    重试
                </el-button>
            </el-alert>
        </template>
        <function-settings
            v-if="widget.kind === 'FUNCTION'"
            v-model:result-variable="widget.resultVariable"
            :binding="widget"
            @update:binding="Object.assign(widget, $event)"
            :definition="definition"
            :fields="fields"
            :source="widget.source"
            @source="setSource(widget, $event)"
            @add-set="emit('addSet', $event)"
            @create="emit('create')"
            @name="widget.name = $event" />
        <p v-if="widget.kind === 'METRIC'">显示筛选后的对象总数。</p>
    </template>
    <event-editor
        v-if="
            controlType(widget.kind) ||
            [
                'BUTTON',
                'ACTION',
                'AGENT',
                'FUNCTION',
                'TABLE',
                'LIST',
                'OBJECT_PICKER',
                'OBJECT_SELECTOR',
                'XY',
                'PIE',
            ].includes(widget.kind)
        "
        v-model="widget.events"
        :kind="widget.kind"
        :definition="definition" />
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElAlert,
    ElMessage,
    ElButton,
    ElFormItem,
    ElInput,
    ElOption,
    ElSelect,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { useWidgetContext } from '../runtime/use-workshop-state'
import type { Widget, Definition, Variable } from './api'
import ControlSettings from './control-settings.vue'
import ButtonSettings from './button-settings.vue'
import SourcePicker from './source-picker.vue'
import AnalysisSettings from './analysis-settings.vue'
import { controlType, selectionOptions } from './widget-library'
import EventEditor from './event-editor.vue'
import AgentSettings from './agent-settings.vue'
import FunctionSettings from './function-settings.vue'
import ResourceSelect from './resource-select.vue'
import { move, setSource } from './layout'
import { useLoad } from './use-load'

const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const variables = computed(() => definition.variables)
const emit = defineEmits<{
    create: []
    createSelection: []
    addSet: [variable: Variable]
}>()
const outputs = computed(() => selectionOptions(definition, widget.value))
const context = useWidgetContext()
const sets = computed(() =>
    variables.value.filter((v) => v.kind === 'OBJECT_SET')
)
const texts = computed(() =>
    variables.value.filter(
        (v) => v.kind !== 'OBJECT_SET' && v.kind !== 'STRING_ARRAY'
    )
)
// 保留模板分隔符，名称中的花括号和反斜杠用唯一的可读转义表示。
function tokenName(name: string) {
    return name
        .replaceAll('\\', '\\\\')
        .replaceAll('{', '\\u007B')
        .replaceAll('}', '\\u007D')
}
function updateText(value: string) {
    if (value.length > 8192) {
        ElMessage.warning('文本及变量引用已超过 8192 个字符，请缩短后重试')
        return
    }
    widget.value.text = value
}
const displayText = computed({
    get: () =>
        widget.value.text.replace(/\{\{([a-zA-Z][\w-]*)\}\}/g, (match, id) => {
            const value = texts.value.find((v) => v.id === id)
            return value ? '{{' + tokenName(value.name) + '}}' : match
        }),
    set: (text: string) => {
        const encoded = text.replace(/\{\{([^{}]+)\}\}/g, (match, name) => {
            const value = texts.value.find((v) => tokenName(v.name) === name)
            return value ? '{{' + value.id + '}}' : match
        })
        updateText(encoded)
    },
})
function insertVariable(id: string) {
    const text = widget.value.text + '{{' + id + '}}'
    updateText(text)
}
const source = computed(() =>
    widget.value.source ? context.source(widget.value.source) : undefined
)
const fields = computed(() => source.value?.fields ?? [])
const {
    data: resource,
    error,
    refresh,
} = useLoad((signal) =>
    widget.value.kind === 'ACTION' && widget.value.refId
        ? fetchResource(signal)
        : undefined
)
async function fetchResource(signal: AbortSignal) {
    const { refId, version } = widget.value
    const r = await context.api.fetchAction(refId, version, signal)
    return { name: r.definition.name }
}
function choose(id: string, version: number, name: string) {
    const w = widget.value
    if (w.refId === id && w.version === version) return
    if (!w.refId) w.name = name
    w.refId = id
    w.version = version
    w.bindings = {}
}
</script>
<style scoped>
.ont-insert {
    margin-top: 8px;
}
.ont-field {
    display: flex;
    align-items: center;
    width: 100%;
}
.ont-field span {
    flex: 1;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.ont-field .el-button {
    margin: 0;
    padding: 4px 6px;
}
p {
    color: var(--el-text-color-secondary);
}
</style>
