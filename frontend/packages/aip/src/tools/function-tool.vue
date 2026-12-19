<template>
    <tool-picker
        v-model="fn"
        name="函数"
        :read="tools.fetchFunctions"
        :label="(r) => r.name + ' · ' + r.code"
        :disabled="(r) => !r.release" />
    <el-form
        v-if="fn"
        label-position="top"
        @submit.prevent>
        <el-form-item label="发布版本">
            <el-input-number
                v-model="release"
                :min="1"
                :max="fn.release"
                :precision="0"
                aria-label="发布版本" />
        </el-form-item>
        <p v-if="reading">正在加载函数定义…</p>
        <template v-if="definition">
            <p>
                {{ definition.name }} · {{ definition.code }}
                {{ definition.description }}
            </p>
            <el-form-item
                v-for="(field, index) in definition.inputs"
                :key="field.name"
                :label="field.name + ' · ' + field.type"
                required>
                <small v-if="field.description">{{ field.description }}</small>
                <template v-if="field.type === 'OBJECT_SET'">
                    <el-radio-group
                        v-model="fields[index].scope"
                        :aria-label="field.name + ' 对象集合'">
                        <el-radio-button value="all">
                            全部可见对象
                        </el-radio-button>
                        <el-radio-button value="filter">
                            关键词筛选
                        </el-radio-button>
                        <el-radio-button
                            v-if="can('object:set:read')"
                            value="saved">
                            已保存的集合
                        </el-radio-button>
                    </el-radio-group>
                    <component
                        v-if="fields[index].scope === 'saved' && field.typeId"
                        :is="tools.SavedSetPicker"
                        :key="field.typeId"
                        v-model="fields[index].saved"
                        :type-id="field.typeId" />
                    <el-input
                        v-if="fields[index].scope === 'filter'"
                        v-model="fields[index].value"
                        :maxlength="128"
                        :aria-label="field.name + ' 检索词'"
                        placeholder="输入对象检索词" />
                </template>
                <el-radio-group
                    v-else-if="field.type === 'BOOLEAN'"
                    v-model="fields[index].value"
                    :aria-label="field.name">
                    <el-radio-button value="true">是</el-radio-button>
                    <el-radio-button value="false">否</el-radio-button>
                </el-radio-group>
                <el-input
                    v-else
                    v-model="fields[index].value"
                    :aria-label="field.name"
                    :placeholder="examples[field.type]"
                    :maxlength="4000" />
            </el-form-item>
            <el-alert
                v-if="!canBind"
                type="warning"
                title="运行该函数需要对象类型和对象实例的读取权限。"
                :closable="false" />
            <el-button
                type="primary"
                :loading="running"
                :disabled="!ready"
                @click="executeSelectedFunction">
                执行函数
            </el-button>
        </template>
    </el-form>
    <el-alert
        v-if="error"
        type="error"
        :title="error"
        :closable="false" />
    <section v-if="result">
        <strong>
            返回值 · {{ definition?.outputType }} · {{ result.elapsedUs }} μs
        </strong>
        <pre>{{ result.value }}</pre>
        <save-knowledge
            v-if="result.status === 'SUCCEEDED'"
            kind="LOGIC"
            :source-id="result.id"
            :title="definition?.name" />
    </section>
</template>
<script lang="ts" setup>
import { ref, computed, watch, shallowRef, onScopeDispose } from 'vue'
import {
    ElFormItem,
    ElForm,
    ElInputNumber,
    ElAlert,
    ElInput,
    ElRadioGroup,
    ElRadioButton,
    ElButton,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { usePermissions } from '@ontoaxis/ui'
import {
    objectScope,
    useTools,
    type Definition,
    type FunctionSummary,
    type SavedSet,
    type Query,
} from './bindings'
import { runFunction } from './api'
import ToolPicker from './tool-picker.vue'
import SaveKnowledge from './save-knowledge.vue'
const props = defineProps<{ session: string }>()
const examples = {
    STRING: '输入文本',
    DATE: 'YYYY-MM-DD',
    NUMBER: '输入数字',
    NUMBER_LIST: '例如 [1, 2]',
    STRING_LIST: '例如 ["A", "B"]',
}
const tools = useTools()
const { can } = usePermissions()
const fn = shallowRef<FunctionSummary>(),
    release = ref(1)
const definition = shallowRef<Definition>(),
    fields = ref<{ scope: string; value: string; saved?: SavedSet }[]>([])
const result = shallowRef<Awaited<ReturnType<typeof runFunction>>>()
const error = ref(''),
    reading = ref(false),
    running = ref(false)
const canBind = computed(
    () =>
        !definition.value?.inputs.some(
            (field) => field.type === 'OBJECT_SET'
        ) ||
        (can('object:type:read') && can('object:instance:read'))
)
const ready = computed(
    () =>
        canBind.value &&
        definition.value?.inputs.every((field, index) => {
            const row = fields.value[index]
            if (field.type === 'OBJECT_SET')
                return (
                    row.scope === 'all' ||
                    (row.scope === 'saved' &&
                        can('object:set:read') &&
                        !!row.saved &&
                        row.saved.summary.typeId === field.typeId) ||
                    (row.scope === 'filter' && !!row.value.trim())
                )
            return !!row.value.trim()
        })
)
let active: AbortController | undefined
function invalidate() {
    active?.abort()
    running.value = false
    result.value = undefined
    error.value = ''
}
watch(fields, invalidate, { deep: true })
watch(
    fn,
    (next) => {
        release.value = next?.release || 1
    },
    { flush: 'sync' }
)
watch([fn, release], async ([selected, version], _, cleanup) => {
    invalidate()
    definition.value = undefined
    reading.value = false
    if (!selected || !version) return
    const controller = new AbortController()
    cleanup(() => controller.abort())
    reading.value = true
    try {
        const data = await tools.fetchFunction(
            selected.id,
            version,
            controller.signal
        )
        if (controller.signal.aborted) return
        fields.value = data.definition.inputs.map(() => ({
            scope: '',
            value: '',
        }))
        definition.value = data.definition
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) reading.value = false
    }
})
async function executeSelectedFunction() {
    if (!fn.value || !ready.value || !definition.value || running.value) return
    invalidate()
    const inputs: Record<string, string> = Object.create(null)
    const objectSets: Record<string, Query> = Object.create(null)
    definition.value.inputs.forEach((field, index) => {
        const row = fields.value[index]
        if (field.type !== 'OBJECT_SET') inputs[field.name] = row.value
        else if (row.scope === 'saved' && row.saved)
            objectSets[field.name] = row.saved.query
        else
            objectSets[field.name] = objectScope(
                row.scope === 'all' ? '' : row.value
            )
    })
    const controller = (active = new AbortController())
    running.value = true
    try {
        const data = await runFunction(
            props.session,
            fn.value.id,
            { release: release.value, inputs, objectSets },
            controller.signal
        )
        if (!controller.signal.aborted) result.value = data
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) running.value = false
    }
}
onScopeDispose(() => active?.abort())
</script>
<style scoped>
section,
.el-alert {
    margin-top: 16px;
}
small {
    display: block;
    width: 100%;
    line-height: 1.6;
    margin: 0 0 6px;
    color: var(--el-text-color-secondary);
}
.el-radio-group + .el-input {
    margin-top: 8px;
}
pre {
    background: var(--el-fill-color-light);
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    padding: 12px;
}
</style>
