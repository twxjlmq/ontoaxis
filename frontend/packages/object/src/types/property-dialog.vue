<template>
    <ont-management-dialog
        :title="initial ? '编辑属性' : '添加属性'"
        save-text="应用"
        @save="apply"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <div class="ont-properties">
                <el-form-item
                    label="属性名称"
                    required>
                    <el-input
                        v-model.trim="draft.name"
                        maxlength="100"
                        placeholder="如订单金额" />
                </el-form-item>
                <el-form-item
                    label="属性 API 名称"
                    required>
                    <el-input
                        v-model.trim="draft.code"
                        :disabled="locked"
                        maxlength="64"
                        placeholder="如 amount" />
                </el-form-item>
                <el-form-item
                    label="属性类型"
                    required>
                    <el-select
                        v-model="draft.type"
                        :disabled="locked"
                        @change="changeType">
                        <el-option
                            v-for="(name, type) in types"
                            :key="type"
                            :value="type"
                            :label="name" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="展示方式"
                    required>
                    <el-select v-model="draft.display">
                        <el-option
                            v-for="(name, fmt) in displays"
                            :key="fmt"
                            :disabled="!supported.includes(fmt)"
                            :value="fmt"
                            :label="name" />
                    </el-select>
                </el-form-item>
                <template v-if="draft.type === 'DECIMAL'">
                    <el-form-item
                        label="精度"
                        required>
                        <el-input-number
                            v-model="draft.precision"
                            :min="1"
                            :max="38"
                            :precision="0" />
                    </el-form-item>
                    <el-form-item
                        label="小数位数"
                        required>
                        <el-input-number
                            v-model="draft.scale"
                            :min="0"
                            :max="draft.precision"
                            :precision="0" />
                    </el-form-item>
                </template>
            </div>
            <el-form-item
                v-if="draft.type === 'ENUM'"
                label="枚举值"
                required>
                <el-select
                    v-model="draft.options"
                    multiple
                    filterable
                    allow-create
                    default-first-option
                    placeholder="每输入一项后按回车"
                    :multiple-limit="100">
                    <el-option
                        v-for="option in draft.options"
                        :key="option"
                        :value="option" />
                </el-select>
            </el-form-item>
            <el-form-item
                v-if="draft.type === 'REFERENCE'"
                label="引用类型"
                required>
                <el-button @click="picker = true">
                    {{ target || '选择对象类型' }}
                </el-button>
            </el-form-item>
            <div class="ont-properties">
                <el-form-item
                    label="来源"
                    required>
                    <el-select
                        v-model="draft.source"
                        :disabled="isKey || locked"
                        @change="draft.field = ''">
                        <el-option
                            v-for="(name, key) in sources"
                            :key="key"
                            :value="key"
                            :disabled="
                                key === 'DATASET' && !definition.datasetId
                            "
                            :label="name" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="draft.source === 'DATASET'"
                    label="映射字段">
                    <el-select
                        v-model="draft.field"
                        :disabled="locked && isKey"
                        filterable
                        clearable
                        placeholder="可稍后映射"
                        @clear="draft.field = ''">
                        <el-option
                            v-for="f in dataset?.fields"
                            :key="f.name"
                            :value="f.name"
                            :label="f.name + ' · ' + f.type" />
                    </el-select>
                </el-form-item>
                <el-form-item label="单位">
                    <el-input
                        v-model.trim="draft.unit"
                        :disabled="locked"
                        maxlength="40"
                        placeholder="如元、千克" />
                </el-form-item>
                <el-form-item
                    v-if="!isKey && draft.type !== 'REFERENCE'"
                    label="默认值">
                    <el-select
                        v-if="draft.type === 'ENUM' || draft.type === 'BOOLEAN'"
                        v-model="draft.defaultValue"
                        clearable
                        placeholder="未配置"
                        @clear="draft.defaultValue = ''">
                        <el-option
                            v-for="option in draft.type === 'ENUM'
                                ? draft.options
                                : ['true', 'false']"
                            :key="option"
                            :value="option" />
                    </el-select>
                    <el-input
                        v-else
                        v-model="draft.defaultValue"
                        maxlength="512"
                        placeholder="未配置" />
                </el-form-item>
                <el-form-item label="必填">
                    <el-switch
                        v-model="draft.required"
                        :disabled="isKey || locked"
                        aria-label="必填" />
                </el-form-item>
                <el-form-item label="查询索引需求">
                    <el-switch
                        v-model="draft.indexed"
                        aria-label="查询索引需求" />
                </el-form-item>
            </div>
            <el-form-item label="说明">
                <el-input
                    v-model="draft.description"
                    type="textarea"
                    maxlength="1000"
                    placeholder="填写含义和使用说明" />
            </el-form-item>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
        </el-form>
        <resource-picker
            v-if="picker"
            reference
            :exclude="id"
            @close="picker = false"
            @type="setReference" />
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount } from 'vue'
import { OntManagementDialog } from '@ontoaxis/ui'
import {
    ElForm,
    ElFormItem,
    ElButton,
    ElInput,
    ElSelect,
    ElOption,
    ElSwitch,
    ElInputNumber,
    ElAlert,
} from 'element-plus'
import {
    fetchDetail,
    type Definition,
    type Dataset,
    type Property,
} from './api'
import {
    types,
    displays,
    sources,
    newProperty,
    presentation,
    propertyCheck,
    displayName,
} from './rules'
import ResourcePicker from './resource-picker.vue'
const { initial, definition, dataset, id, locked } = defineProps<{
    locked: boolean
    initial?: Property
    definition: Definition
    dataset?: Dataset
    id?: string
}>()
const emit = defineEmits<{ close: []; apply: [value: Property] }>()
const draft = ref<Property>(
    initial
        ? { ...initial, options: [...initial.options] }
        : newProperty(!!definition.datasetId)
)
const isKey = !!initial && definition.identity.includes(initial.code)
const picker = ref(false),
    error = ref(''),
    target = ref('')
const supported = computed(() => [
    'TEXT',
    presentation(draft.value.type),
    ...(isKey || definition.titleProperty === initial?.code ? [] : ['HIDDEN']),
    ...(draft.value.type === 'STRING' ? ['BADGE'] : []),
])
const controller = new AbortController()
if (initial?.referenceTypeId) {
    target.value = '读取引用类型…'
    fetchDetail(initial.referenceTypeId, 0, controller.signal)
        .then((detail) => {
            if (!controller.signal.aborted)
                target.value = displayName(detail.definition)
        })
        .catch(() => {
            if (!controller.signal.aborted)
                target.value = '引用不可用，重新选择'
        })
}
function setReference(value: string, name: string) {
    controller.abort()
    draft.value.referenceTypeId = value
    target.value = name
    picker.value = false
}
function changeType() {
    const p = draft.value
    controller.abort()
    p.precision = p.type === 'DECIMAL' ? 18 : 0
    p.scale = p.type === 'DECIMAL' ? 2 : 0
    p.options = []
    p.defaultValue = ''
    p.referenceTypeId = ''
    target.value = ''
    p.display = presentation(p.type)
}
function apply() {
    const p = draft.value
    error.value =
        propertyCheck(
            p,
            definition.properties.filter((item) => item.code !== initial?.code)
        ) ?? ''
    if (!error.value) emit('apply', p)
}
onBeforeUnmount(() => controller.abort())
</script>
<style scoped>
.ont-properties {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    column-gap: 16px;
}
@media (max-width: 560px) {
    .ont-properties {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
