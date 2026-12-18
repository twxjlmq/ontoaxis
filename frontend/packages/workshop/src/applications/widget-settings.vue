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
            label="对象集合"
            :required="widget.kind !== 'FUNCTION'">
            <el-select
                :model-value="widget.source || undefined"
                filterable
                :clearable="widget.kind === 'FUNCTION'"
                placeholder="选择对象集合变量"
                @change="setSource(widget, $event)">
                <el-option
                    v-for="item in sets"
                    :key="item.id"
                    :value="item.id"
                    :label="item.name" />
            </el-select>
            <el-button
                v-if="variables.length < 50"
                link
                type="primary"
                @click="emit('create')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建对象集合
            </el-button>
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
            v-if="['PIVOT', 'XY', 'PIE'].includes(widget.kind)"
            v-model="widget"
            :fields="fields"
            :loading="source?.loading" />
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
        <template v-if="widget.kind === 'ACTION' || widget.kind === 'FUNCTION'">
            <el-form-item
                :label="widget.kind === 'ACTION' ? '动作类型' : 'Logic 函数'"
                required>
                <resource-select
                    :kind="widget.kind"
                    :key="widget.kind + widget.source"
                    :type-id="source?.typeId"
                    :label="
                        widget.kind === 'ACTION' ? '动作类型' : 'Logic 函数'
                    "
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
            <template v-if="resource && widget.kind === 'FUNCTION'">
                <div
                    v-for="input in resource.inputs"
                    :key="input.name"
                    class="ont-binding">
                    <b>{{ input.name }} · {{ input.type }}</b>
                    <el-select
                        :aria-label="input.name + ' 参数来源'"
                        :model-value="mode(input.name)"
                        @change="changeMode(input.name, $event)">
                        <el-option
                            label="固定值"
                            value="fixed" />
                        <el-option
                            label="变量"
                            value="variable"
                            :disabled="!scalars.length" />
                        <el-option
                            label="对象属性"
                            value="field"
                            :disabled="!fields.length" />
                    </el-select>
                    <el-select
                        v-if="mode(input.name) === 'field'"
                        v-model="widget.bindings[input.name]"
                        :aria-label="input.name + ' 绑定属性'"
                        filterable>
                        <el-option
                            v-for="f in fields"
                            :key="f.code"
                            :label="f.name"
                            :value="'$field.' + f.code" />
                    </el-select>
                    <el-select
                        v-else-if="mode(input.name) === 'variable'"
                        v-model="widget.bindings[input.name]"
                        :aria-label="input.name + ' 绑定变量'"
                        filterable>
                        <el-option
                            v-for="v in scalars"
                            :key="v.id"
                            :label="v.name"
                            :value="'$var.' + v.id" />
                    </el-select>
                    <el-input
                        v-else
                        :aria-label="input.name + ' 固定值'"
                        placeholder="输入固定值"
                        maxlength="8191"
                        :model-value="literal(input.name)"
                        @update:model-value="setLiteral(input.name, $event)" />
                </div>
            </template>
        </template>
        <p v-if="widget.kind === 'METRIC'">显示筛选后的对象总数。</p>
    </template>
    <event-editor
        v-if="
            controlType(widget.kind) ||
            [
                'BUTTON',
                'ACTION',
                'TABLE',
                'LIST',
                'OBJECT_PICKER',
                'OBJECT_SELECTOR',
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
import type { Widget, Definition } from './api'
import ControlSettings from './control-settings.vue'
import ButtonSettings from './button-settings.vue'
import AnalysisSettings from './analysis-settings.vue'
import { controlType, selectionOptions } from './widget-library'
import EventEditor from './event-editor.vue'
import { isStatic } from './transforms'
import ResourceSelect from './resource-select.vue'
import { move, setSource } from './layout'
import { useLoad } from './use-load'

const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const variables = computed(() => definition.variables)
const emit = defineEmits<{ create: []; createSelection: [] }>()
const outputs = computed(() => selectionOptions(definition, widget.value))
const context = useWidgetContext()
const sets = computed(() =>
    variables.value.filter((v) => v.kind === 'OBJECT_SET')
)
const texts = computed(() =>
    variables.value.filter((v) => v.kind !== 'OBJECT_SET')
)
const scalars = computed(() =>
    texts.value.filter((v) => isStatic(definition, v))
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
    widget.value.refId ? fetchResource(signal) : undefined
)
async function fetchResource(signal: AbortSignal) {
    const { kind, refId, version } = widget.value
    if (kind === 'FUNCTION') {
        const r = await context.api.fetchFunction(refId, version, signal)
        return { name: r.definition.name, inputs: r.definition.inputs }
    }
    const r = await context.api.fetchAction(refId, version, signal)
    return { name: r.definition.name, inputs: [] }
}
function choose(id: string, version: number, name: string) {
    const w = widget.value
    if (w.refId === id && w.version === version) return
    if (!w.refId) w.name = name
    w.refId = id
    w.version = version
    w.bindings = {}
}
function mode(key: string) {
    const v = Object.hasOwn(widget.value.bindings, key)
        ? widget.value.bindings[key]
        : ''
    return v.startsWith('$field.')
        ? 'field'
        : v.startsWith('$var.')
          ? 'variable'
          : 'fixed'
}
function changeMode(key: string, value: string) {
    const first = fields.value[0],
        variable = scalars.value[0]
    widget.value.bindings[key] =
        value === 'field' && first
            ? '$field.' + first.code
            : value === 'variable' && variable
              ? '$var.' + variable.id
              : ''
}
function literal(key: string) {
    const v = Object.hasOwn(widget.value.bindings, key)
        ? widget.value.bindings[key]
        : ''
    return v.startsWith('$$') ? v.slice(1) : v
}
function setLiteral(key: string, value: string) {
    widget.value.bindings[key] = value.startsWith('$') ? '$' + value : value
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
.ont-binding {
    display: grid;
    gap: 8px;
    margin-bottom: 16px;
}
p {
    color: var(--el-text-color-secondary);
}
</style>
