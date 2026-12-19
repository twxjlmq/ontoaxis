<template>
    <section class="ont-board">
        <article class="ont-ends">
            <header>
                <ont-icon name="lucide:log-in" />
                <strong>输入</strong>
                <small>{{ draft.inputs.length }} / 12</small>
                <el-button
                    v-if="!disabled"
                    link
                    type="primary"
                    :disabled="draft.inputs.length >= 12"
                    @click="editName('', 'input')">
                    添加输入
                </el-button>
            </header>
            <div class="ont-inputs">
                <small v-if="!draft.inputs.length">
                    无需输入即可运行固定内容。
                </small>
                <el-tag
                    v-for="key in draft.inputs"
                    :key="key"
                    :closable="!disabled && !referenced(key)"
                    @close="
                        draft.inputs = draft.inputs.filter((n) => n !== key)
                    ">
                    <el-button
                        link
                        :disabled="disabled"
                        :title="
                            referenced(key)
                                ? '正在被引用，点击改名'
                                : '点击改名'
                        "
                        @click="editName(key, 'input')">
                        {{ key }}
                    </el-button>
                </el-tag>
            </div>
        </article>
        <article
            v-for="(b, i) in draft.blocks"
            :key="b.name"
            :id="'ont-logic-' + b.name"
            :class="{ 'ont-focus': active === b.name }">
            <header>
                <el-button
                    text
                    size="small"
                    :aria-label="
                        (folded.has(b.name) ? '展开 ' : '收起 ') + b.name
                    "
                    @click="toggleBlockFold(b.name)">
                    <ont-icon
                        :name="
                            folded.has(b.name)
                                ? 'lucide:chevron-right'
                                : 'lucide:chevron-down'
                        " />
                </el-button>
                <strong>{{ kinds[b.kind] }}</strong>
                <el-button
                    link
                    type="primary"
                    :disabled="disabled"
                    @click="editName(b.name, 'block')">
                    {{ b.name }}
                </el-button>
                <el-tag
                    v-if="b.name === draft.output"
                    size="small">
                    输出
                </el-tag>
                <el-button
                    v-if="evaluate"
                    text
                    size="small"
                    :aria-label="'评估步骤 ' + b.name"
                    :title="'使用 ' + b.name + ' 的输出添加测试用例'"
                    @click="emit('evaluate', b.name)">
                    <ont-icon name="lucide:flask-conical" />
                </el-button>
                <div
                    v-if="!disabled"
                    class="ont-controls">
                    <el-button
                        text
                        size="small"
                        :disabled="!i || uses(b, draft.blocks[i - 1].name)"
                        :aria-label="'上移 ' + b.name"
                        @click="move(i, -1)">
                        <ont-icon name="lucide:arrow-up" />
                    </el-button>
                    <el-button
                        text
                        size="small"
                        :disabled="
                            !draft.blocks[i + 1] ||
                            uses(draft.blocks[i + 1], b.name)
                        "
                        :aria-label="'下移 ' + b.name"
                        @click="move(i, 1)">
                        <ont-icon name="lucide:arrow-down" />
                    </el-button>
                    <el-button
                        text
                        size="small"
                        type="danger"
                        :disabled="referenced(b.name)"
                        :title="
                            referenced(b.name)
                                ? '先移除后续步骤和输出中的引用'
                                : '删除步骤'
                        "
                        :aria-label="'删除 ' + b.name"
                        @click="draft.blocks.splice(i, 1)">
                        <ont-icon name="lucide:trash-2" />
                    </el-button>
                </div>
            </header>
            <block-fields
                v-show="!folded.has(b.name)"
                class="ont-fields"
                v-model="draft.blocks[i]"
                :models="models"
                :disabled="disabled"
                :available="variables(draft, i)"
                :previous-actions="
                    draft.blocks
                        .slice(0, i)
                        .filter((step) => step.kind === 'ACTION')
                        .map((step) => step.name)
                "
                @status="status" />
        </article>
        <section
            v-if="!disabled"
            class="ont-add">
            <small>添加步骤 · {{ draft.blocks.length }} / 12</small>
            <div>
                <el-button
                    v-for="kind in options"
                    :key="kind"
                    :disabled="
                        draft.blocks.length >= 12 ||
                        (['LLM', 'AGENT'].includes(kind) &&
                            draft.blocks.filter(external).length >= 4)
                    "
                    size="small"
                    @click="append(kind)">
                    <ont-icon :name="icons[kind]" />
                    {{ kinds[kind] }}
                </el-button>
            </div>
        </section>
        <article class="ont-ends">
            <header class="ont-output">
                <ont-icon name="lucide:log-out" />
                <strong>输出</strong>
            </header>
            <el-form
                class="ont-output-form"
                label-position="top"
                :disabled="disabled"
                size="small"
                @submit.prevent>
                <el-form-item label="输出变量">
                    <el-select
                        v-model="draft.output"
                        aria-label="输出变量"
                        :value-on-clear="''"
                        clearable
                        filterable
                        placeholder="选择变量">
                        <el-option
                            v-for="name in variables(draft)"
                            :key="name"
                            :value="name" />
                    </el-select>
                </el-form-item>
                <el-form-item label="输出类型">
                    <el-select
                        v-model="draft.outputType"
                        aria-label="输出类型"
                        placeholder="选择类型">
                        <el-option
                            v-for="(label, key) in outputs"
                            :key="key"
                            :label="label"
                            :value="key" />
                    </el-select>
                </el-form-item>
            </el-form>
            <small
                v-if="draft.outputType === 'EDITS'"
                class="ont-edits-note">
                本体编辑会返回所有动作的变更摘要。运行预览不会写入本体。
            </small>
        </article>
        <ont-management-dialog
            v-if="naming && !disabled"
            :title="old ? '重命名变量' : '添加输入'"
            save-text="确定"
            :save-disabled="!nameValid"
            @close="naming = false"
            @save="applyName">
            <el-form
                label-position="top"
                @submit.prevent="applyName">
                <el-form-item
                    :label="target === 'input' ? '输入名称' : '步骤变量名'"
                    required>
                    <el-input
                        v-model="name"
                        maxlength="64"
                        placeholder="使用字母、数字和下划线，不能以数字开头" />
                </el-form-item>
            </el-form>
            <small v-if="name && !nameValid">请填写唯一的英文标识符。</small>
            <small v-else-if="old">
                重命名会同步更新参数绑定和输出。请另外核对指令正文。
            </small>
        </ont-management-dialog>
    </section>
</template>
<script lang="ts" setup>
import { computed, ref, nextTick } from 'vue'
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElTag,
} from 'element-plus'
import { OntManagementDialog, OntIcon, usePermissions } from '@ontoaxis/ui'
import { kinds, outputs, type Definition } from './api'
import {
    identifier,
    external,
    variables,
    uses,
    rename,
    type Kind,
    type ResourceStatus,
} from './rules'
import type { fetchModels } from '../chat/api'
import BlockFields from './block-fields.vue'
defineProps<{
    evaluate: boolean
    models: Awaited<ReturnType<typeof fetchModels>>
    disabled: boolean
}>()
const draft = defineModel<Definition>({ required: true })
const emit = defineEmits<{
    status: [name: string, state: ResourceStatus]
    evaluate: [name: string]
    renamed: [old: string, name: string]
}>()
function status(name: string, state: ResourceStatus) {
    emit('status', name, state)
}
const { can } = usePermissions()
const icons: Record<Kind, string> = {
    VARIABLE: 'lucide:variable',
    FUNCTION: 'lucide:function-square',
    LLM: 'lucide:sparkles',
    AGENT: 'lucide:bot',
    WIKI: 'lucide:book-open',
    CONDITION: 'lucide:git-branch',
    ACTION: 'lucide:zap',
    OBJECT_READ: 'lucide:box',
}
const options = computed(() => {
    const result: Kind[] = ['VARIABLE']
    if (can('wiki:article:read')) result.push('WIKI')
    if (can('system:llm-provider:execute')) {
        result.push('LLM')
        if (can('aip:agent:read') && can('aip:agent:execute'))
            result.push('AGENT')
    }
    if (can('logic:function:read') && can('logic:function:execute'))
        result.push('FUNCTION')
    if (can('object:type:read') && can('object:instance:read')) {
        result.push('OBJECT_READ')
        if (
            can('object:action:read') &&
            can('object:action:execute') &&
            can('object:link:read')
        )
            result.push('ACTION')
    }
    result.push('CONDITION')
    return result
})
const folded = ref(new Set<string>()),
    active = ref('')
const naming = ref(false),
    target = ref(''),
    old = ref(''),
    name = ref('')
const nameValid = computed(
    () =>
        identifier.test(name.value) &&
        !variables(draft.value).includes(name.value)
)
function editName(current: string, kind: string) {
    old.value = name.value = current
    target.value = kind
    naming.value = true
}
function applyName() {
    if (!nameValid.value) return
    if (old.value) {
        rename(draft.value, old.value, name.value)
        if (target.value === 'input') emit('renamed', old.value, name.value)
    } else draft.value.inputs.push(name.value)
    naming.value = false
}
function toggleBlockFold(key: string) {
    if (folded.value.has(key)) folded.value.delete(key)
    else folded.value.add(key)
}
function referenced(name: string) {
    return (
        draft.value.output === name ||
        draft.value.blocks.some((b) => uses(b, name))
    )
}
function move(i: number, by: number) {
    const list = draft.value.blocks
    list.splice(i + by, 0, list.splice(i, 1)[0])
}
function append(kind: Kind) {
    const names = variables(draft.value)
    const prefix = kind.toLowerCase()
    let n = 1
    while (names.includes(prefix + n)) n++
    const key = prefix + n
    draft.value.blocks.push({
        name: key,
        kind,
        prompt: '',
        resourceId: '',
        version: 0,
        model: '',
        bindings: {},
    })
    if (!draft.value.output) draft.value.output = key
    void reveal(key)
}
async function reveal(name: string) {
    active.value = name
    folded.value.delete(name)
    await nextTick()
    document
        .getElementById('ont-logic-' + name)
        ?.scrollIntoView({ block: 'nearest' })
}
defineExpose({ reveal })
</script>
<style scoped>
.ont-board {
    background: var(--el-fill-color-lighter);
    padding: 18px;
    overflow: auto;
}
article,
.ont-add {
    position: relative;
    margin: 0 auto 28px;
    max-width: 780px;
}
article {
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: 5px;
}
article:not(:last-of-type):after,
.ont-add:after {
    content: '';
    position: absolute;
    left: 50%;
    top: 100%;
    height: 28px;
    width: 1px;
    background: var(--el-border-color);
}
.ont-ends {
    max-width: 480px;
}
.ont-focus {
    border-color: var(--el-color-primary);
}
header,
.ont-inputs,
.ont-add div,
.ont-controls {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
}
header {
    padding: 8px 10px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-controls,
header small {
    margin-left: auto;
}
.el-button {
    margin: 0;
}
.ont-add {
    text-align: center;
}
.ont-add div {
    justify-content: center;
    margin-top: 8px;
}
.ont-fields,
.ont-inputs,
.ont-output-form {
    padding: 14px;
}
.ont-output-form {
    display: grid;
    grid-template-columns: minmax(0, 1.4fr) minmax(100px, 1fr);
    gap: 10px;
}
.ont-output {
    background: var(--el-color-primary-light-9);
}
.ont-edits-note {
    display: block;
    padding: 0 14px 14px;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
