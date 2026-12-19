<template>
    <ont-management-dialog
        :title="current ? '变量配置' : objectOnly ? '新建对象集合' : '添加变量'"
        width="min(94vw,540px)"
        :save-text="readonly ? '' : '确定'"
        @close="emit('close')"
        @save="save">
        <el-form
            label-position="top"
            :disabled="readonly"
            @submit.prevent>
            <el-form-item
                v-if="!bindingKind"
                label="变量类型"
                required>
                <el-select
                    v-model="draft.kind"
                    :disabled="used.length > 0"
                    @change="reset">
                    <el-option
                        v-for="(title, value) in variables"
                        :key="value"
                        :value="value"
                        :label="title" />
                </el-select>
            </el-form-item>
            <el-form-item
                v-if="draft.kind !== 'STRING_ARRAY'"
                label="值的来源">
                <el-select
                    :model-value="draft.transform ? 'transform' : 'fixed'"
                    :disabled="locked"
                    @change="changeSource">
                    <el-option
                        value="fixed"
                        :label="
                            draft.kind === 'OBJECT_SET' ? '对象类型' : '固定值'
                        " />
                    <el-option
                        value="transform"
                        :label="
                            draft.kind === 'OBJECT_SET'
                                ? '集合运算'
                                : '变量转换'
                        " />
                </el-select>
            </el-form-item>
            <template v-if="draft.transform">
                <el-form-item
                    label="转换操作"
                    required>
                    <el-select
                        v-model="draft.transform.kind"
                        @change="setOperation">
                        <el-option
                            v-for="op in available"
                            :key="op"
                            :label="operations[op][0]"
                            :value="op" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="输入变量"
                    required>
                    <el-select
                        v-model="draft.transform.left"
                        filterable
                        no-data-text="请先添加相应类型的变量"
                        @change="leftChanged">
                        <el-option
                            v-for="v in candidates"
                            :key="v.id"
                            :label="v.name"
                            :value="v.id" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="!unary(draft.transform.kind)"
                    label="第二个变量"
                    required>
                    <el-select
                        v-model="draft.transform.right"
                        filterable
                        :disabled="!draft.transform.left"
                        placeholder="选择同类型变量">
                        <el-option
                            v-for="v in others"
                            :key="v.id"
                            :label="v.name"
                            :value="v.id" />
                    </el-select>
                </el-form-item>
                <p v-if="draft.transform.kind === 'SUBTRACT'">
                    从输入集合中排除第二个集合包含的对象。
                </p>
                <p
                    v-if="preview !== undefined"
                    class="ont-preview">
                    计算结果 · {{ preview || '空值' }}
                </p>
            </template>
            <el-form-item
                v-else-if="draft.kind === 'OBJECT_SET'"
                label="对象类型"
                required>
                <resource-select
                    kind="OBJECT_SET"
                    label="对象类型"
                    :selected="draft.typeId"
                    :disabled="used.length > 0 && !!current?.typeId"
                    :current="
                        selected ||
                        data?.summary.name ||
                        (error ? '类型不可用' : '')
                    "
                    @choose="choose" />
                <el-button
                    v-if="error"
                    text
                    @click="refresh">
                    重新加载对象类型
                </el-button>
            </el-form-item>
            <el-form-item
                v-if="
                    draft.kind === 'OBJECT_SET' &&
                    !draft.transform &&
                    draft.typeId &&
                    (can('object:set:read') || useSaved)
                "
                label="对象范围">
                <el-radio-group
                    v-model="useSaved"
                    @change="changeScope">
                    <el-radio-button :value="false">按类型查询</el-radio-button>
                    <el-radio-button
                        :value="true"
                        :disabled="!can('object:set:read')">
                        已保存集合
                    </el-radio-button>
                </el-radio-group>
                <template v-if="useSaved">
                    <p>固定所选版本，仍按使用者的权限读取成员。</p>
                    <component
                        v-if="can('object:set:read')"
                        :is="api.SavedSetPicker"
                        :key="draft.id + ':' + draft.typeId"
                        :type-id="draft.typeId"
                        :initial-id="draft.savedSetId"
                        :initial-version="draft.savedSetVersion"
                        @picked="pickSet"
                        @pending="resolved = false"
                        @error="resolved = false" />
                    <el-alert
                        v-else
                        title="没有读取已保存集合的权限。"
                        :closable="false"
                        type="warning" />
                </template>
            </el-form-item>
            <el-form-item
                label="变量名称"
                required>
                <el-input
                    v-model="draft.name"
                    maxlength="100"
                    placeholder="输入便于识别的变量名称" />
            </el-form-item>
            <el-form-item
                v-if="draft.kind !== 'OBJECT_SET' && !draft.transform"
                label="初始值">
                <el-select
                    v-if="draft.kind === 'BOOLEAN'"
                    v-model="draft.value">
                    <el-option
                        value="true"
                        label="真" />
                    <el-option
                        value="false"
                        label="假" />
                </el-select>
                <template v-else-if="draft.kind === 'STRING_ARRAY'">
                    <el-input
                        v-model="arrayText"
                        type="textarea"
                        :rows="5"
                        placeholder="每行一个值" />
                    <small>最多 100 个不同的值，每个值最多 256 个字符。</small>
                </template>
                <el-input
                    v-else
                    v-model="draft.value"
                    maxlength="8192"
                    :placeholder="
                        draft.kind === 'NUMBER'
                            ? '请输入十进制数字'
                            : '输入文本'
                    " />
            </el-form-item>
        </el-form>
        <variable-lineage
            v-if="current || draft.transform"
            :key="draft.id"
            :definition="definition"
            :draft="draft" />
        <p v-if="used.length">解除引用后可更换类型或删除。</p>
        <div v-if="current && !readonly">
            <el-button
                link
                type="primary"
                :disabled="definition.variables.length >= 50"
                @click="copy(false)">
                复制变量
            </el-button>
            <el-button
                link
                type="primary"
                :disabled="definition.variables.length >= 50"
                v-if="draft.kind !== 'STRING_ARRAY'"
                @click="copy(true)">
                基于当前变量新建
            </el-button>
            <el-button
                v-if="!used.length"
                link
                type="danger"
                @click="confirm = true">
                删除变量
            </el-button>
        </div>
        <el-alert
            v-if="warning"
            type="error"
            :closable="false"
            :title="warning" />
        <ont-confirm-dialog
            v-if="confirm"
            title="删除变量"
            message="确认删除此变量吗？"
            confirm-icon="lucide:trash"
            @confirm="emit('remove')"
            @close="confirm = false" />
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElAlert,
    ElButton,
    ElInput,
    ElSelect,
    ElOption,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    usePermissions,
} from '@ontoaxis/ui'
import type { SavedSet } from '../runtime'
import {
    variables,
    type Definition,
    type Variable,
    type Transform,
} from './api'
import {
    calculate,
    inputs,
    isStatic,
    operations,
    unary,
    validateVariables,
} from './transforms'
import { functionInput } from './events'
import VariableLineage from './variable-lineage.vue'
import { references, newId } from './layout'
import { useLoad } from './use-load'
import { useWorkshopApi } from '../runtime/api'
import ResourceSelect from './resource-select.vue'

const { variable, definition, readonly, bindingKind } = defineProps<{
    definition: Definition
    variable?: Variable
    readonly: boolean
    bindingKind?: Variable['kind']
}>()
const emit = defineEmits<{ close: []; save: [value: Variable]; remove: [] }>()
const objectOnly = computed(() => bindingKind === 'OBJECT_SET')
const draft = ref<Variable>(
    variable
        ? clone(variable)
        : {
              kind: bindingKind ?? 'OBJECT_SET',
              value: bindingKind === 'BOOLEAN' ? 'false' : '',
              typeId: '',
              id: newId(),
              name: '',
          }
)
const arrayText = ref(draft.value.values?.join('\n') ?? '')
const { can } = usePermissions()
const useSaved = ref(!!draft.value.savedSetId),
    resolved = ref(false)
function pickSet(set?: SavedSet) {
    resolved.value = !!set
    draft.value.savedSetId = set?.summary.id
    draft.value.savedSetVersion = set?.summary.version
}
function changeScope() {
    pickSet()
}
function resetScope() {
    useSaved.value = false
    pickSet()
}
const current = computed(() =>
    variable?.id === draft.value.id ? variable : undefined
)
const locked = computed(
    () =>
        (!!bindingKind && !objectOnly.value) ||
        (!!current.value &&
            !current.value.transform &&
            (!isStatic(definition, current.value) ||
                functionInput(definition, current.value)))
)
function clone(v: Variable): Variable {
    return { ...v, transform: v.transform ? { ...v.transform } : undefined }
}
const available = computed(() =>
    (Object.keys(operations) as Transform['kind'][]).filter(
        (k) => operations[k][1] === draft.value.kind
    )
)
const candidates = computed(() => {
    const t = draft.value.transform
    if (!t) return []
    const vs = definition.variables.filter(
        (v) =>
            v.id !== draft.value.id &&
            (!used.value.length ||
                !current.value?.typeId ||
                current.value.typeId === v.typeId)
    )
    return inputs(t, vs)
})
const others = computed(() => {
    const t = draft.value.transform
    if (!t) return []
    return inputs(
        t,
        candidates.value,
        candidates.value.find((v) => v.id === t.left)
    )
})
const proposed = computed(() => [
    ...definition.variables.filter((v) => v.id !== draft.value.id),
    draft.value,
])
const preview = computed(() =>
    draft.value.transform
        ? calculate(proposed.value, {})[draft.value.id]
        : undefined
)
function leftChanged() {
    const t = draft.value.transform
    if (!t) return
    t.right = ''
    draft.value.typeId =
        candidates.value.find((v) => v.id === t.left)?.typeId ?? ''
}
function setOperation(kind: Transform['kind']) {
    resetScope()
    draft.value.transform = { kind, left: '', right: '' }
    draft.value.value = ''
    leftChanged()
}
function changeSource(source: string) {
    reset()
    if (source === 'transform') setOperation(available.value[0])
    else if (used.value.length && current.value?.typeId)
        draft.value.typeId = current.value.typeId
}
function copy(derived: boolean) {
    const parent = current.value
    if (!parent) return
    draft.value = {
        ...clone(parent),
        id: newId(),
        name: parent.name.slice(0, 90) + (derived ? '（转换）' : '（副本）'),
    }
    warning.value = ''
    selected.value = ''
    arrayText.value = parent.values?.join('\n') ?? ''
    useSaved.value = !!parent.savedSetId
    resolved.value = false
    if (!derived) return
    const operation = available.value.find(
        (k) => operations[k][2] === parent.kind
    )
    if (!operation) return
    setOperation(operation)
    const t = draft.value.transform
    if (t) t.left = parent.id
    leftChanged()
}
const used = computed(() => references(definition, draft.value))
const selected = ref(''),
    warning = ref(''),
    confirm = ref(false)
const api = useWorkshopApi()
const { data, error, refresh } = useLoad((signal) =>
    !draft.value.transform && !selected.value && draft.value.typeId
        ? api.fetchDetail(draft.value.typeId, 0, signal)
        : undefined
)
function choose(id: string, _version: number, name: string) {
    if (draft.value.typeId !== id) resetScope()
    if (!draft.value.name.trim() || draft.value.name === selected.value)
        draft.value.name = name
    draft.value.typeId = id
    selected.value = name
}
function reset() {
    resetScope()
    draft.value.transform = undefined
    delete draft.value.values
    arrayText.value = ''
    warning.value = ''
    selected.value = ''
    draft.value.typeId = ''
    draft.value.value = draft.value.kind === 'BOOLEAN' ? 'false' : ''
}
function save() {
    if (readonly) return
    const v = draft.value
    if (
        useSaved.value &&
        (!resolved.value || !v.savedSetId || !v.savedSetVersion)
    ) {
        warning.value = '请选择可读取的对象集合版本'
        return
    }
    if (v.kind === 'STRING_ARRAY') {
        const values = arrayText.value
            .split('\n')
            .map((line) => line.trim())
            .filter(Boolean)
        if (values.length > 100 || values.some((item) => item.length > 256)) {
            warning.value = '最多 100 个值，每个值最多 256 个字符'
            return
        }
        if (new Set(values).size !== values.length) {
            warning.value = '请删除重复的值'
            return
        }
        v.values = values
    }
    const issue = validateVariables(proposed.value)
    if (issue) warning.value = issue
    else if (
        v.transform &&
        v.kind !== 'OBJECT_SET' &&
        preview.value === undefined
    )
        warning.value = '无法计算结果，请检查输入值和长度'
    else if (v.kind === 'OBJECT_SET' && !v.typeId)
        warning.value = '请选择对象类型'
    else if (!v.name.trim()) warning.value = '请输入变量名称'
    else if (
        definition.variables.some(
            (o) => o.id !== v.id && o.name.trim() === v.name.trim()
        )
    )
        warning.value = '变量名称已存在'
    else if (
        v.kind === 'NUMBER' &&
        v.value &&
        !/^[+-]?[0-9]+(?:[.][0-9]+)?$/.test(v.value)
    )
        warning.value = '请输入有效的十进制数字'
    else emit('save', { ...v, name: v.name.trim() })
}
</script>
<style scoped>
.ont-preview {
    max-height: 80px;
    overflow: auto;
    overflow-wrap: anywhere;
    background: var(--el-fill-color-light);
    padding: 8px;
}
</style>
