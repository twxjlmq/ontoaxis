<template>
    <el-form
        label-position="top"
        :disabled="disabled"
        @submit.prevent>
        <el-form-item label="模型">
            <el-select
                :model-value="selected"
                placeholder="搜索已注册模型"
                filterable
                clearable
                @update:model-value="select">
                <el-option
                    v-for="item in models"
                    :key="item.key"
                    :value="item.key"
                    :label="item.label" />
            </el-select>
            <el-alert
                v-if="draft.model && !selected"
                type="warning"
                :closable="false"
                :title="
                    draft.model + ' 不可用或提供商版本已变化，请重新选择。'
                " />
        </el-form-item>
        <el-form-item label="系统指令">
            <el-input
                ref="instructions"
                v-model="draft.instructions"
                type="textarea"
                maxlength="12000"
                :rows="6"
                placeholder="描述助手如何完成任务，输入 / 引用变量或工具"
                @input="checkSlash"
                @keydown.esc="slash = -1" />
            <div
                v-if="slash >= 0"
                class="ont-slash">
                <el-button
                    v-for="row in mentions"
                    :key="row.name"
                    text
                    @click="mention(row.name)">
                    {{ row.name }} · {{ row.label }}
                </el-button>
                <small v-if="!mentions.length">
                    先添加可见变量或工具，再插入引用。
                </small>
            </div>
        </el-form-item>
        <el-form-item :label="'温度 · ' + draft.temperature">
            <el-slider
                v-model="draft.temperature"
                :min="0"
                :max="1"
                :step="0.05"
                :marks="{
                    0: '0',
                    0.25: '0.25',
                    0.5: '0.5',
                    0.75: '0.75',
                    1: '1',
                }"
                aria-label="温度" />
        </el-form-item>
        <header>
            <strong>检索资料 · {{ draft.references.length }} / 3</strong>
            <el-button
                v-if="can('wiki:article:read')"
                link
                type="primary"
                :disabled="draft.references.length >= 3"
                @click="choosing = !choosing">
                {{ choosing ? '收起' : '添加知识' }}
            </el-button>
        </header>
        <div
            v-for="r in draft.references"
            :key="r.id"
            class="ont-resource">
            <el-button
                link
                type="primary"
                @click="emit('citation', r.id, r.release)">
                {{ titles[r.id] || '查看知识' }} · V{{ r.release }}
            </el-button>
            <el-button
                link
                type="danger"
                @click="
                    draft.references = draft.references.filter(
                        (x) => x.id !== r.id
                    )
                ">
                移除
            </el-button>
        </div>
        <search-pane
            v-if="choosing"
            v-slot="{ row }"
            name="知识"
            :read="fetchSources"
            class="ont-search">
            <el-button
                text
                :disabled="
                    disabled || draft.references.some((r) => r.id === row.id)
                "
                @click="add(row)">
                {{ row.title }} · V{{ row.release }}
            </el-button>
        </search-pane>
        <header>
            <strong>应用状态 · {{ draft.variables.length }}</strong>
            <el-button
                link
                type="primary"
                :disabled="draft.variables.length >= 20"
                @click="
                    edit({
                        name: '',
                        kind: 'STRING',
                        visible: false,
                        description: '',
                        value: '',
                        setId: '',
                        setVersion: 0,
                        objectTypeId: '',
                    })
                ">
                添加变量
            </el-button>
        </header>
        <div
            v-for="v in draft.variables"
            :key="v.name"
            class="ont-resource">
            <el-button
                link
                type="primary"
                @click="edit(v, true)">
                {{ v.name }}
            </el-button>
            <small>
                {{ v.kind === 'STRING' ? '文本' : '集合 V' + v.setVersion }}
                <template v-if="v.outputFrom">
                    · 取自 {{ v.outputFrom }}
                </template>
                <template v-if="v.citationFrom">
                    · 引用 {{ v.citationFrom }}
                </template>
                ·
                {{ v.visible ? '可见' : '隐藏' }}
            </small>
            <el-button
                link
                type="danger"
                @click="
                    draft.variables = draft.variables.filter((x) => x !== v)
                ">
                移除
            </el-button>
        </div>
        <header>
            <strong>工具 · {{ draft.tools.length }}</strong>
            <el-button
                link
                type="primary"
                :disabled="draft.tools.length >= 20"
                @click="
                    edit({
                        kind: 'CLARIFY',
                        name: '',
                        description: '',
                        refId: '',
                        version: 0,
                    })
                ">
                添加工具
            </el-button>
        </header>
        <div
            v-for="t in draft.tools"
            :key="t.name"
            class="ont-resource">
            <el-button
                link
                type="primary"
                @click="edit(t, true)">
                {{ t.name }}
            </el-button>
            <small>
                {{ toolNames[t.kind] }} {{ t.version ? 'V' + t.version : '' }}
            </small>
            <el-button
                link
                type="danger"
                @click="draft.tools = draft.tools.filter((x) => x !== t)">
                移除
            </el-button>
        </div>
    </el-form>
    <resource-dialog
        v-if="item && !disabled"
        :item="item"
        :variables="draft.variables"
        :sources="draft.tools"
        :editing="editing"
        :used="used"
        @close="item = undefined"
        @save="save" />
</template>
<script lang="ts" setup>
import { computed, ref, nextTick, shallowRef } from 'vue'
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElSlider,
    ElAlert,
} from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { type Definition, type Variable, type Tool, toolNames } from './api'
import { fetchModels, fetchSources, type Source } from '../chat/api'
import SearchPane from '../chat/search-pane.vue'
import ResourceDialog from './resource-dialog.vue'
const props = defineProps<{
    titles: Record<string, string>
    models: Awaited<ReturnType<typeof fetchModels>>
    disabled: boolean
}>()
const draft = defineModel<Definition>({ required: true })
const emit = defineEmits<{ citation: [id: string, release: number] }>()
const { can } = usePermissions()
const selected = computed(
    () =>
        props.models.find(
            (m) =>
                m.providerId === draft.value.providerId &&
                m.providerVersion === draft.value.providerVersion &&
                m.model === draft.value.model
        )?.key
)
function select(key?: string) {
    const row = props.models.find((m) => m.key === key)
    Object.assign(draft.value, {
        model: row?.model ?? '',
        providerId: row?.providerId ?? '',
        providerVersion: row?.providerVersion ?? 0,
    })
}
const instructions = ref<InstanceType<typeof ElInput>>(),
    slash = ref(-1)
const mentions = computed(() => [
    ...draft.value.variables
        .filter((v) => v.visible)
        .map((v) => ({ name: v.name, label: '变量' })),
    ...draft.value.tools.map((t) => ({ name: t.name, label: '工具' })),
])
function checkSlash(text: string) {
    const i = (instructions.value?.textarea?.selectionStart ?? 0) - 1
    slash.value = text[i] === '/' ? i : -1
}
async function mention(name: string) {
    const start = slash.value
    if (start < 0) return
    const text = draft.value.instructions
    const prefix = text.slice(0, start + 1) + name + ' '
    draft.value.instructions = prefix + text.slice(start + 1)
    slash.value = -1
    await nextTick()
    instructions.value?.focus()
    instructions.value?.textarea?.setSelectionRange(
        prefix.length,
        prefix.length
    )
}
const choosing = ref(false)
function add(source: Source) {
    draft.value.references.push({ id: source.id, release: source.release })

    choosing.value = false
}
const item = shallowRef<Variable | Tool>(),
    editing = ref(false)
const used = computed(() =>
    [...draft.value.variables, ...draft.value.tools]
        .filter((x) => x !== item.value)
        .map((x) => x.name)
)
function edit(row: Variable | Tool, existing = false) {
    item.value = row
    editing.value = existing
}
function save(row: Variable | Tool) {
    const old = item.value
    if ('visible' in row) {
        const i = draft.value.variables.findIndex((x) => x === old)
        if (i < 0) draft.value.variables.push(row)
        else draft.value.variables[i] = row
    } else {
        const i = draft.value.tools.findIndex((x) => x === old)
        if (i < 0) draft.value.tools.push(row)
        else draft.value.tools[i] = row
    }
    item.value = undefined
}
</script>
<style scoped>
header,
.ont-resource {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 6px;
}
header {
    border-top: 1px solid var(--el-border-color-lighter);
    margin-top: 24px;
    padding: 12px 0;
}
.ont-resource {
    padding: 6px 0;
}
.ont-resource .el-button:first-child {
    white-space: normal;
    overflow-wrap: anywhere;
}
.ont-slash,
.ont-search {
    max-height: 240px;
    overflow: auto;
}
small {
    color: var(--el-text-color-secondary);
}
.el-slider {
    margin: 0 14px 20px;
}
</style>
