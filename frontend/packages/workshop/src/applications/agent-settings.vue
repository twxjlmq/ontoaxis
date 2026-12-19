<template>
    <el-form-item
        label="已发布的助手"
        required>
        <el-select
            aria-label="已发布的助手"
            :model-value="widget.refId || undefined"
            :loading="loading"
            filterable
            remote
            :remote-method="search"
            placeholder="搜索助手"
            @change="choose">
            <el-option
                v-for="item in options"
                :key="item.id"
                :label="item.name"
                :value="item.id" />
        </el-select>
    </el-form-item>
    <div v-if="widget.refId">
        固定使用 V{{ widget.version }}
        <el-button
            v-if="latest && latest.release !== widget.version"
            text
            type="primary"
            @click="choose(latest.id)">
            切换到 V{{ latest.release }}
        </el-button>
    </div>
    <el-alert
        v-if="error"
        type="error"
        :closable="false"
        :title="error">
        <el-button
            text
            @click="retry">
            重试
        </el-button>
    </el-alert>
    <el-form-item
        v-for="key in inputs"
        :key="key"
        :label="key">
        <el-select
            :aria-label="key"
            :model-value="widget.bindings[key]"
            placeholder="使用助手默认值"
            clearable
            @change="(value: string) => bind(key, value)">
            <el-option
                v-for="v in strings"
                :key="v.id"
                :label="v.name"
                :value="'$var.' + v.id"
                :disabled="widget.resultVariable === v.id" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-for="set in sets"
        :key="set.name"
        :label="set.name + ' · 对象集合输出'">
        <el-select
            :aria-label="set.name + ' · 对象集合输出'"
            :model-value="widget.bindings[set.name]"
            placeholder="仅在对话中使用"
            clearable
            @change="(value: string) => bind(set.name, value)">
            <el-option
                v-for="v in destinations(set)"
                :key="v.id"
                :label="v.name"
                :value="agentOutputPrefix + v.id" />
        </el-select>
    </el-form-item>
    <el-form-item label="将答复写入变量">
        <el-select
            v-model="widget.resultVariable"
            clearable
            aria-label="将答复写入变量"
            placeholder="仅在对话中显示">
            <el-option
                v-for="v in outputs"
                :key="v.id"
                :label="v.name"
                :value="v.id" />
        </el-select>
    </el-form-item>
</template>
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElAlert, ElButton, ElSelect, ElOption, ElFormItem } from 'element-plus'
import { useWorkshopApi } from '../runtime/api'
import { writtenSets } from './widget-library'
import { agentOutputPrefix, isWritable, usesFunctionVariable } from './events'
import { message, type Definition, type Widget } from './api'

const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const api = useWorkshopApi()
const options = ref<Awaited<ReturnType<typeof api.studioAgents>>>([])
const inputs = ref<string[]>([])
type SetOutput = Awaited<ReturnType<typeof api.studioInputs>>['sets'][number]
const sets = ref<SetOutput[]>([])
function destinations(set: SetOutput) {
    const written = writtenSets(definition, widget.value.id + ':' + set.name)
    return definition.variables.filter(
        (v) =>
            v.kind === 'OBJECT_SET' &&
            v.typeId.toLowerCase() === set.typeId.toLowerCase() &&
            isWritable(definition, v) &&
            !written.has(v.id)
    )
}
const strings = computed(() =>
    definition.variables.filter((v) => v.kind === 'STRING')
)
const outputs = computed(() =>
    strings.value.filter(
        (v) =>
            isWritable(definition, v) &&
            !usesFunctionVariable(widget.value, v.id)
    )
)
const latest = computed(() =>
    options.value.find((item) => item.id === widget.value.refId)
)
const loading = ref(false)
const error = ref('')
let lookup = 0
async function search(keyword: string) {
    const request = ++lookup
    loading.value = true
    try {
        const result = await api.studioAgents(keyword)
        if (request === lookup) options.value = result
    } catch (e) {
        if (request === lookup) error.value = message(e)
    } finally {
        if (request === lookup) loading.value = false
    }
}
function choose(id: string) {
    const item = options.value.find((option) => option.id === id)
    if (!item) return
    widget.value = {
        ...widget.value,
        refId: id,
        name: item.name,
        version: item.release,
        bindings: {},
    }
}
function bind(key: string, value: string) {
    const bindings = { ...widget.value.bindings }
    if (value) bindings[key] = value
    else delete bindings[key]
    widget.value = { ...widget.value, bindings }
}
const reload = ref(0)
function retry() {
    error.value = ''
    reload.value++
    void search('')
}
onMounted(() => search(''))
watch(
    () => [widget.value.refId, widget.value.version, reload.value],
    async (_, __, cleanup) => {
        let active = true
        cleanup(() => {
            active = false
        })
        inputs.value = []
        sets.value = []
        if (!widget.value.refId || !widget.value.version) return
        try {
            const names = await api.studioInputs(
                widget.value.refId,
                widget.value.version
            )
            if (active) {
                inputs.value = names.strings
                sets.value = names.sets
                error.value = ''
            }
        } catch (e) {
            if (active) error.value = message(e)
        }
    },
    { immediate: true }
)
</script>
