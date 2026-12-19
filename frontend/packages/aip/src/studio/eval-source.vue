<template>
    <el-button
        v-if="allowed"
        :disabled="disabled || remaining < 1"
        @click="open">
        从对象集合生成
    </el-button>
    <ont-management-dialog
        v-if="opened"
        title="从对象集合生成用例"
        description="按集合当前排序取样。每个对象对应一条用例，仅保存映射和样本指纹。"
        @close="close">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item
                label="对象类型"
                required>
                <tool-picker
                    v-model="type"
                    :read="tools.listTypes"
                    :size="50"
                    name="对象类型"
                    :label="(row) => row.name + ' · ' + row.code" />
            </el-form-item>
            <el-form-item
                v-if="type"
                label="对象集合与版本"
                required>
                <component
                    :is="tools.SavedSetPicker"
                    :key="type.id"
                    :type-id="type.id"
                    @picked="selectSet"
                    @pending="selectSet()"
                    @error="selectSet()" />
            </el-form-item>
            <template v-if="selected">
                <span v-if="loading">正在读取可见属性…</span>
                <template v-else-if="fields.length">
                    <div class="ont-eval-mapping">
                        <el-form-item
                            v-for="name in inputs"
                            :key="name"
                            :label="'输入 · ' + name"
                            required>
                            <el-select
                                v-model="bindings[name]"
                                :aria-label="'映射输入 ' + name"
                                filterable
                                placeholder="选择对象属性">
                                <el-option
                                    v-for="field in fields"
                                    :key="field.code"
                                    :value="field.code"
                                    :label="field.name + ' · ' + field.code" />
                            </el-select>
                        </el-form-item>
                        <el-form-item
                            label="预期输出"
                            :required="!inputs.length">
                            <el-select
                                v-model="expected"
                                aria-label="映射预期输出"
                                :clearable="!!inputs.length"
                                value-on-clear=""
                                filterable
                                :placeholder="
                                    inputs.length
                                        ? '留空后手工填写'
                                        : '选择对象属性'
                                ">
                                <el-option
                                    v-for="field in fields"
                                    :key="field.code"
                                    :value="field.code"
                                    :label="field.name + ' · ' + field.code" />
                            </el-select>
                        </el-form-item>
                        <el-form-item
                            label="最多生成用例数"
                            required>
                            <el-input-number
                                v-model="limit"
                                aria-label="最多生成用例数"
                                :min="1"
                                :max="remaining"
                                :precision="0" />
                        </el-form-item>
                    </div>
                </template>
                <el-button
                    v-else
                    link
                    @click="selectSet(selected)">
                    重新读取属性
                </el-button>
            </template>
            <el-alert
                v-if="error"
                type="error"
                :closable="false"
                :title="error" />
            <el-alert
                v-if="rows.length"
                type="success"
                :closable="false"
                :title="
                    '已核验 ' +
                    rows.length +
                    ' 条样本 · ' +
                    selected?.summary.name +
                    ' V' +
                    selected?.summary.version
                "
                description="运行前会再次校验对象和映射值。如有变化，请重新生成用例。" />
        </el-form>
        <template #footer>
            <el-button @click="close">取消</el-button>
            <el-button
                v-if="!rows.length"
                type="primary"
                :loading="busy"
                :disabled="!ready"
                @click="preview">
                预览样本
            </el-button>
            <el-button
                v-else
                type="primary"
                :disabled="disabled || rows.length > remaining"
                @click="append">
                添加 {{ rows.length }} 条用例
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInputNumber,
    ElOption,
    ElSelect,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { useTools, type ObjectType, type SavedSet } from '../tools/bindings'
import ToolPicker from '../tools/tool-picker.vue'
import { visibleFields } from './visible-fields'
import { previewEvalSources, type EvalSource } from './eval-source'

const props = defineProps<{
    inputs: readonly string[]
    remaining: number
    disabled?: boolean
}>()
const emit = defineEmits<{ append: [sources: EvalSource[]] }>()
const { can } = usePermissions()
const tools = useTools()
const allowed = computed(
    () =>
        can('object:set:read') &&
        can('object:type:read') &&
        can('object:instance:read')
)
const opened = ref(false)
const type = shallowRef<ObjectType>()
const selected = shallowRef<SavedSet>()
const fields = shallowRef<Awaited<ReturnType<typeof visibleFields>>>([])
const bindings = ref<Record<string, string>>(Object.create(null))
const expected = ref('')
const limit = ref(1)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const rows = shallowRef<EvalSource[]>([])
const ready = computed(
    () =>
        allowed.value &&
        !props.disabled &&
        selected.value &&
        limit.value > 0 &&
        limit.value <= props.remaining &&
        fields.value.length &&
        props.inputs.every((name) => !!bindings.value[name]) &&
        (props.inputs.length > 0 || !!expected.value)
)
let reading: AbortController | undefined
let previewing: AbortController | undefined

function resetPreview() {
    previewing?.abort()
    rows.value = []
    error.value = ''
    busy.value = false
}
watch([bindings, expected, limit], resetPreview, { deep: true, flush: 'sync' })
watch(type, () => selectSet(), { flush: 'sync' })
watch([() => props.inputs.join(','), () => props.remaining, allowed], () => {
    if (opened.value) close()
})
onScopeDispose(() => {
    reading?.abort()
    previewing?.abort()
})

function open() {
    limit.value = Math.min(8, props.remaining)
    opened.value = true
}
function close() {
    opened.value = false
    type.value = undefined
    resetPreview()
}

async function selectSet(set?: SavedSet) {
    reading?.abort()
    loading.value = false
    selected.value = set
    bindings.value = Object.create(null)
    expected.value = ''
    fields.value = []
    if (!set || set.summary.typeId !== type.value?.id) return
    const request = new AbortController()
    reading = request
    loading.value = true
    try {
        const result = await visibleFields(
            tools,
            set.summary.typeId,
            request.signal
        )
        if (request.signal.aborted) return
        fields.value = result
        if (!result.length) error.value = '该类型没有可映射的公开属性。'
        for (const name of props.inputs) {
            if (result.some((field) => field.code === name))
                bindings.value[name] = name
        }
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!request.signal.aborted) loading.value = false
    }
}

async function preview() {
    const current = selected.value?.summary
    if (!current || !ready.value || busy.value) return
    resetPreview()
    const request = new AbortController()
    previewing = request
    busy.value = true
    try {
        const samples = await previewEvalSources(
            {
                setId: current.id,
                setVersion: current.version,
                bindings: { ...bindings.value },
                expectedProperty: expected.value,
                limit: limit.value,
            },
            request.signal
        )
        if (request.signal.aborted) return
        rows.value = samples
        if (!samples.length) error.value = '集合当前没有可见样本，请更换集合。'
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!request.signal.aborted) busy.value = false
    }
}

function append() {
    if (
        !ready.value ||
        !rows.value.length ||
        rows.value.length > props.remaining
    )
        return
    emit('append', rows.value)
    close()
}
</script>
<style scoped>
.ont-eval-mapping {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
    column-gap: 16px;
}
</style>
