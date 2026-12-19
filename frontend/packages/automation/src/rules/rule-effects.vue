<template>
    <el-form
        label-position="top"
        @submit.prevent>
        <p>按顺序执行。拖动手柄或使用箭头调整顺序，步骤失败时停止后续执行。</p>
        <section
            v-for="(s, i) in d.steps"
            :key="s.key"
            :class="{ 'ont-target': target === i }"
            @dragover.prevent="over(i)"
            @drop.prevent="drop(i)">
            <header>
                <span
                    draggable="true"
                    @dragstart="drag($event, i)"
                    @dragend="clear"
                    title="拖动调整顺序">
                    <ont-icon name="lucide:grip-vertical" />
                </span>
                <ont-icon :name="effectIcons[s.kind]" />
                <el-button
                    class="ont-title"
                    text
                    :aria-expanded="!collapsed.has(s.key)"
                    @click="toggleStepFold(s.key)">
                    {{ i + 1 }}. {{ s.name || effectNames[s.kind] }}
                    <ont-icon
                        :name="
                            collapsed.has(s.key)
                                ? 'lucide:chevron-right'
                                : 'lucide:chevron-down'
                        " />
                </el-button>
                <el-button
                    text
                    circle
                    :disabled="i === 0"
                    :aria-label="'上移步骤 ' + (i + 1)"
                    @click="move(i, i - 1)">
                    <ont-icon name="lucide:arrow-up" />
                </el-button>
                <el-button
                    text
                    circle
                    :disabled="i === d.steps.length - 1"
                    :aria-label="'下移步骤 ' + (i + 1)"
                    @click="move(i, i + 1)">
                    <ont-icon name="lucide:arrow-down" />
                </el-button>
                <el-button
                    text
                    circle
                    :aria-label="'移除步骤 ' + (i + 1)"
                    @click="remove(i)">
                    <ont-icon name="lucide:trash" />
                </el-button>
            </header>
            <effect-editor
                v-show="!collapsed.has(s.key)"
                v-model="d.steps[i]"
                :refs="refs"
                :d="d"
                :index="i" />
        </section>
        <div class="ont-add">
            <el-button
                v-for="(label, kind) in effectNames"
                :key="kind"
                :aria-label="'添加' + label"
                :disabled="d.steps.length >= 20"
                @click="add(kind)">
                <ont-icon :name="effectIcons[kind]" />
                {{ label }}
            </el-button>
        </div>
        <p v-if="d.steps.length >= 20">已达到 20 个步骤的上限。</p>
    </el-form>
</template>
<script lang="ts" setup>
import { reactive, ref } from 'vue'
import { ElForm, ElButton, ElMessage } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { effectIcons, effectNames, type Definition, type Step } from './api'
import { emptyStep, type References } from './rule-state'
import EffectEditor from './effect-editor.vue'
defineProps<{ refs: References }>()
const d = defineModel<Definition>({ required: true })
const collapsed = reactive(new Set<string>())
const active = ref<number>(),
    target = ref<number>()
function toggleStepFold(key: string) {
    if (collapsed.has(key)) collapsed.delete(key)
    else collapsed.add(key)
}
function add(kind: Step['kind']) {
    let n = d.value.steps.length + 1
    while (d.value.steps.some((s) => s.key === 'step' + n)) n++
    d.value.steps.push(emptyStep(kind, 'step' + n))
}
function dependsOn(s: Step, key: string) {
    return (
        s.condition === key ||
        Object.values(s.bindings).includes('$step.' + key)
    )
}
function remove(i: number) {
    const rows = d.value.steps
    const key = rows[i].key
    if (rows.some((s) => dependsOn(s, key))) {
        ElMessage.warning('请先解除其他步骤对该函数结果的引用')
        return
    }
    collapsed.delete(key)
    rows.splice(i, 1)
}
function move(from: number, to: number) {
    const ordered = [...d.value.steps]
    ordered.splice(to, 0, ...ordered.splice(from, 1))
    if (
        ordered.some((s, i) =>
            ordered.slice(i + 1).some((later) => dependsOn(s, later.key))
        )
    ) {
        ElMessage.warning('被引用的函数必须排在使用其结果的步骤之前')
        return
    }
    d.value.steps = ordered
}
function drag(event: DragEvent, i: number) {
    active.value = i
    event.dataTransfer?.setData('text/plain', d.value.steps[i].key)
}
function over(i: number) {
    if (active.value !== undefined) target.value = i
}
function drop(i: number) {
    if (active.value !== undefined) move(active.value, i)
    clear()
}
function clear() {
    active.value = target.value = undefined
}
</script>
<style scoped>
section {
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    margin-bottom: 16px;
    background: var(--el-bg-color);
}
.ont-target {
    border-color: var(--el-color-primary);
}
header,
.ont-add {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px;
}
header {
    background: var(--el-fill-color-lighter);
}
header > i {
    font-size: 18px;
    color: var(--el-color-primary);
}
header > span {
    cursor: grab;
    color: var(--el-text-color-secondary);
}
.ont-title {
    flex: 1;
    justify-content: flex-start;
    min-width: 0;
    font-weight: 600;
}
.ont-title :deep(span) {
    display: block;
    overflow: hidden;
    text-overflow: ellipsis;
}
.ont-title :deep(i) {
    margin-left: 6px;
}
.el-button {
    margin-left: 0;
}
p {
    color: var(--el-text-color-regular);
    font-size: 13px;
    line-height: 1.6;
}
.ont-add {
    flex-wrap: wrap;
    border: 1px dashed var(--el-border-color);
    justify-content: center;
    gap: 10px;
}
.ont-add :deep(i) {
    color: var(--el-color-primary);
    margin-right: 6px;
}
</style>
