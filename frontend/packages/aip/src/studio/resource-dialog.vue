<template>
    <ont-management-dialog
        :title="editing ? '修改' + label : '添加' + label"
        save-text="确定"
        :save-disabled="!valid"
        @close="emit('close')"
        @save="save">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item
                :label="label + '名称'"
                required>
                <el-input
                    v-model="draft.name"
                    maxlength="64"
                    placeholder="用于系统指令中的引用" />
            </el-form-item>
            <el-form-item label="说明">
                <el-input
                    v-model="draft.description"
                    type="textarea"
                    maxlength="500"
                    placeholder="描述适用场景和使用规则" />
            </el-form-item>
            <template v-if="'visible' in draft">
                <el-form-item label="变量类型">
                    <el-radio-group
                        v-model="draft.kind"
                        @change="resetType">
                        <el-radio-button value="STRING">文本</el-radio-button>
                        <el-radio-button
                            value="OBJECT_SET"
                            :disabled="
                                !allowed.OBJECT || !can('object:set:read')
                            ">
                            对象集合
                        </el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <el-form-item
                    v-if="draft.kind === 'STRING'"
                    label="默认值">
                    <el-input
                        v-model="draft.value"
                        type="textarea"
                        maxlength="2000"
                        placeholder="运行时可覆盖" />
                </el-form-item>
                <template v-else>
                    <el-form-item
                        label="对象类型"
                        required>
                        <el-button
                            v-if="draft.objectTypeId && !object"
                            text
                            bg
                            @click="resetType">
                            更换 · {{ draft.objectTypeId }}
                        </el-button>
                        <tool-picker
                            v-else
                            v-model="object"
                            :read="tools.listTypes"
                            :size="50"
                            name="对象类型"
                            :label="(r) => r.name + ' · ' + r.code"
                            @update:model-value="setType" />
                    </el-form-item>
                    <el-form-item
                        v-if="draft.objectTypeId"
                        label="固定集合和版本"
                        required>
                        <component
                            :is="tools.SavedSetPicker"
                            :key="draft.objectTypeId"
                            :type-id="draft.objectTypeId"
                            :initial-id="draft.setId"
                            :initial-version="draft.setVersion"
                            @picked="picked"
                            @pending="waiting = true"
                            @error="waiting = true" />
                    </el-form-item>
                </template>
                <template
                    v-if="draft.kind === 'OBJECT_SET' && draft.objectTypeId">
                    <el-form-item label="自动更新 · 查询或上下文输出">
                        <el-select
                            v-model="draft.outputFrom"
                            clearable
                            value-on-clear=""
                            placeholder="不自动更新"
                            no-data-text="请先添加同类型的对象查询或可见集合">
                            <el-option
                                v-for="source in compatible"
                                :key="source.name"
                                :label="source.label"
                                :value="source.name" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="点击对象引用时更新">
                        <el-select
                            v-model="draft.citationFrom"
                            clearable
                            value-on-clear=""
                            placeholder="不联动"
                            no-data-text="请先添加同类型的对象查询或可见集合">
                            <el-option
                                v-for="source in compatible"
                                :key="source.name"
                                :label="source.label"
                                :value="source.name" />
                        </el-select>
                    </el-form-item>
                    <p>
                        自动更新取本轮最后一次查询的完整结果，最多 100
                        个对象。点击引用只选中该对象。下轮仅使用与固定集合的交集，清空对话后恢复初始范围。
                    </p>
                </template>
                <el-checkbox v-model="draft.visible">
                    {{
                        draft.kind === 'STRING'
                            ? '将值提供给模型'
                            : '每轮检索所选集合并将结果提供给模型'
                    }}
                </el-checkbox>
            </template>
            <template v-else>
                <el-form-item
                    label="工具类型"
                    required>
                    <el-select
                        v-model="draft.kind"
                        placeholder="选择工具"
                        @change="resetTool">
                        <el-option
                            v-for="(name, key) in toolNames"
                            :key="key"
                            :value="key"
                            :label="name"
                            :disabled="!allowed[key]" />
                    </el-select>
                </el-form-item>
                <p v-if="draft.kind === 'CONTEXT_FUNCTION'">
                    每轮检索时使用当前问题作为
                    question，其他参数按名称绑定应用变量。
                </p>
                <p v-if="draft.kind === 'ACTION'">
                    仅生成建议。实际提交前仍须由用户预览和确认。
                </p>
                <template v-if="needsResource">
                    <el-button
                        v-if="draft.refId"
                        text
                        bg
                        @click="resetTool">
                        更换 · {{ target || draft.refId }}
                        {{ draft.version ? 'V' + draft.version : '' }}
                    </el-button>
                    <tool-picker
                        v-else-if="draft.kind === 'OBJECT'"
                        name="对象类型"
                        :read="tools.listTypes"
                        :size="50"
                        :label="(r) => r.name + ' · ' + r.code"
                        @update:model-value="
                            (r) => r && assign(r.id, r.name)
                        " />
                    <tool-picker
                        v-else-if="draft.kind === 'LINK'"
                        name="关联类型"
                        :read="tools.fetchLinks"
                        :label="
                            (r) =>
                                r.definition.forwardName +
                                ' · ' +
                                r.sourceTypeName +
                                ' → ' +
                                r.targetTypeName
                        "
                        @update:model-value="
                            (r) => r && assign(r.id, r.definition.forwardName)
                        " />
                    <tool-picker
                        v-else-if="draft.kind === 'ACTION'"
                        name="动作"
                        :read="tools.fetchActions"
                        :label="(r) => r.definition.name + ' · ' + r.typeName"
                        :disabled="(r) => r.definition.status === 'DEPRECATED'"
                        @update:model-value="
                            (r) =>
                                r && assign(r.id, r.definition.name, r.version)
                        " />
                    <tool-picker
                        v-else
                        name="函数"
                        :read="tools.fetchFunctions"
                        :label="(r) => r.name + ' · V' + r.release"
                        :disabled="(r) => !r.release"
                        @update:model-value="
                            (r) => r && assign(r.id, r.name, r.release)
                        " />
                </template>
            </template>
            <el-alert
                v-if="duplicate"
                type="warning"
                title="名称已经被使用。"
                :closable="false" />
        </el-form>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElCheckbox,
    ElRadioGroup,
    ElRadioButton,
    ElButton,
    ElSelect,
    ElOption,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { type Variable, type Tool, toolNames } from './api'
import { useTools, type ObjectType, type SavedSet } from '../tools/bindings'
import ToolPicker from '../tools/tool-picker.vue'
const props = defineProps<{
    item: Tool | Variable
    editing: boolean
    used: string[]
    variables: Variable[]
    sources: Tool[]
}>()
const emit = defineEmits<{ save: [item: Tool | Variable]; close: [] }>()
const draft = ref({ ...props.item }),
    object = shallowRef<ObjectType>(),
    target = ref(''),
    waiting = ref(false)
const tools = useTools(),
    { can } = usePermissions()
const label = 'visible' in props.item ? '变量' : '工具'
const allowed = computed(() => {
    const objects = can('object:type:read') && can('object:instance:read')
    const logic = can('logic:function:read') && can('logic:function:execute')
    return {
        OBJECT: objects,
        LINK: objects && can('object:link:read'),
        FUNCTION: logic,
        CONTEXT_FUNCTION: logic,
        ACTION:
            objects &&
            can('object:action:read') &&
            can('object:action:execute'),
        CLARIFY: true,
        STATE: true,
    }
})
const compatible = computed(() => {
    const d = draft.value
    if (!('visible' in d) || !d.objectTypeId) return []
    const type = d.objectTypeId.toLowerCase()
    return [
        ...props.sources
            .filter(
                (t) => t.kind === 'OBJECT' && t.refId.toLowerCase() === type
            )
            .map((t) => ({ name: t.name, label: '对象查询 · ' + t.name })),
        ...props.variables
            .filter(
                (v) =>
                    v !== props.item &&
                    v.visible &&
                    v.kind === 'OBJECT_SET' &&
                    v.objectTypeId.toLowerCase() === type
            )
            .map((v) => ({ name: v.name, label: '集合上下文 · ' + v.name })),
        ...(d.visible && d.name.trim()
            ? [{ name: d.name.trim(), label: '当前集合 · ' + d.name.trim() }]
            : []),
    ]
})
const needsResource = computed(
    () => !['STATE', 'CLARIFY'].includes(draft.value.kind)
)
const duplicate = computed(() =>
    props.used.some(
        (name) => name.toLowerCase() === draft.value.name.trim().toLowerCase()
    )
)
const valid = computed(() => {
    const d = draft.value
    if (!d.name.trim() || duplicate.value || waiting.value) return false
    if ('visible' in d)
        return (
            d.kind === 'STRING' ||
            !!(
                d.objectTypeId &&
                d.setId &&
                d.setVersion &&
                [d.outputFrom, d.citationFrom].every(
                    (name) =>
                        !name ||
                        compatible.value.some((source) => source.name === name)
                )
            )
        )
    return allowed.value[d.kind] && (!needsResource.value || !!d.refId)
})
function resetType() {
    const d = draft.value
    if (!('visible' in d)) return
    d.outputFrom = d.citationFrom = ''
    d.objectTypeId = d.setId = d.value = ''
    d.setVersion = 0
    waiting.value = false
    object.value = undefined
}
function setType(row?: ObjectType) {
    const d = draft.value
    if (!('visible' in d)) return
    d.outputFrom = d.citationFrom = ''
    d.objectTypeId = row?.id ?? ''
    d.setId = ''
    d.setVersion = 0
    waiting.value = false
}
function picked(set?: SavedSet) {
    const d = draft.value
    if (!('visible' in d)) return
    d.setId = set?.summary.id ?? ''
    d.setVersion = set?.summary.version ?? 0
    waiting.value = false
}
function resetTool() {
    const d = draft.value
    if ('visible' in d) return
    d.refId = ''
    d.version = 0
    target.value = ''
}
function assign(id: string, name: string, version = 0) {
    const d = draft.value
    if ('visible' in d) return
    d.refId = id
    d.version = version
    target.value = name
    if (!d.name.trim()) d.name = name.slice(0, 64)
}
function save() {
    if (valid.value)
        emit('save', { ...draft.value, name: draft.value.name.trim() })
}
</script>
<style scoped>
p {
    color: var(--el-text-color-secondary);
    margin: 8px 0;
}
</style>
