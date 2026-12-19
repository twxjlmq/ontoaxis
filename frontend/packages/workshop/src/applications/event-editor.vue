<template>
    <header>
        <strong>{{ title }}</strong>
        <el-button
            text
            type="primary"
            :disabled="steps.length >= 20"
            @click="add">
            <template #icon><ont-icon name="lucide:plus" /></template>
            添加事件
        </el-button>
    </header>
    <p v-if="steps.length > 1">按顺序触发，可拖动排序。</p>
    <el-card
        v-for="(step, i) in steps"
        :key="keyFor(step)"
        class="ont-step"
        shadow="never"
        :body-style="{ padding: '10px' }"
        :class="{ 'ont-dropping': hover === step }"
        @dragover.prevent="hover = step"
        @drop.prevent="drop(i)">
        <header>
            <span
                :draggable="!disabled"
                @dragstart="start($event, step)"
                @dragend="resetDrag">
                <ont-icon name="lucide:grip-vertical" />
                事件 {{ i + 1 }}
            </span>
            <el-button
                text
                :disabled="i === 0"
                aria-label="上移事件"
                @click="move(steps, step, -1)">
                <ont-icon name="lucide:arrow-up" />
            </el-button>
            <el-button
                text
                :disabled="i === steps.length - 1"
                aria-label="下移事件"
                @click="move(steps, step, 1)">
                <ont-icon name="lucide:arrow-down" />
            </el-button>
            <el-button
                text
                type="danger"
                aria-label="删除事件"
                @click="steps.splice(i, 1)">
                <ont-icon name="lucide:trash" />
            </el-button>
        </header>
        <el-form-item label="事件类型">
            <el-select
                v-model="step.kind"
                filterable
                @change="step.source = step.target = ''">
                <el-option
                    v-for="(name, kind) in events"
                    :key="kind"
                    :value="kind"
                    :label="name" />
            </el-select>
        </el-form-item>
        <el-form-item
            label="目标"
            required>
            <el-select
                :model-value="
                    options[step.kind].some((t) => t.id === step.target)
                        ? step.target
                        : undefined
                "
                filterable
                no-data-text="请先配置对应变量、页面或分区"
                @change="setTarget(step, $event)">
                <el-option
                    v-for="t in options[step.kind]"
                    :key="t.id"
                    :label="t.name"
                    :value="t.id" />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="step.kind === 'SET'"
            label="来源变量"
            required>
            <el-select
                v-model="step.source"
                filterable
                :disabled="!step.target"
                placeholder="选择同类型变量">
                <el-option
                    v-for="v in sources(definition, step.target)"
                    :key="v.id"
                    :label="v.name"
                    :value="v.id" />
            </el-select>
        </el-form-item>
        <el-form-item label="执行条件">
            <el-select
                v-model="step.when"
                clearable
                :value-on-clear="''"
                filterable
                placeholder="始终执行"
                no-data-text="请先添加布尔变量">
                <el-option
                    v-for="v in conditions"
                    :key="v.id"
                    :label="v.name + ' 为真'"
                    :value="v.id" />
            </el-select>
        </el-form-item>
    </el-card>
</template>
<script lang="ts" setup>
import { computed, shallowRef } from 'vue'
import {
    ElButton,
    ElCard,
    ElFormItem,
    ElSelect,
    ElOption,
    useFormDisabled,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Definition, Widget, WorkshopEvent } from './api'
import { events, sources, targets } from './events'
import { move, newId } from './layout'

const steps = defineModel<WorkshopEvent[]>({ default: () => [] })
const { definition, kind } = defineProps<{
    definition: Definition
    kind: Widget['kind']
}>()
const disabled = useFormDisabled()
const title = computed(() =>
    kind === 'AGENT'
        ? '助手答复后'
        : kind === 'FUNCTION'
          ? '函数成功后'
          : kind === 'TABLE'
            ? '选中行时'
            : kind === 'ACTION'
              ? '动作成功后'
              : kind === 'BUTTON' || kind === 'BUTTON_GROUP'
                ? '点击时'
                : kind === 'XY' ||
                    kind === 'PIE' ||
                    kind === 'LIST' ||
                    kind === 'OBJECT_PICKER' ||
                    kind === 'OBJECT_SELECTOR'
                  ? '选择变化时'
                  : '值变化时'
)
const conditions = computed(() =>
    definition.variables.filter((v) => v.kind === 'BOOLEAN')
)
const options = computed(() =>
    Object.fromEntries<ReturnType<typeof targets>>(
        Object.keys(events).map((kind) => [
            kind,
            targets(definition, kind as WorkshopEvent['kind']),
        ])
    )
)
const keys = new WeakMap<WorkshopEvent, string>()
function keyFor(step: WorkshopEvent) {
    const key = keys.get(step) ?? newId()
    keys.set(step, key)
    return key
}
function add() {
    if (steps.value.length >= 20) return
    steps.value = [
        ...steps.value,
        { kind: 'NAVIGATE', target: '', source: '', when: '' },
    ]
}
function setTarget(step: WorkshopEvent, target: string) {
    step.target = target
    step.source = ''
}
const dragging = shallowRef<WorkshopEvent>()
const hover = shallowRef<WorkshopEvent>()
function start(e: DragEvent, step: WorkshopEvent) {
    if (disabled.value) return
    dragging.value = step
    e.dataTransfer?.setData('text/plain', keyFor(step))
}
function resetDrag() {
    dragging.value = hover.value = undefined
}
function drop(i: number) {
    if (dragging.value && !disabled.value)
        move(
            steps.value,
            dragging.value,
            i - steps.value.indexOf(dragging.value)
        )
    resetDrag()
}
</script>
<style scoped>
header,
span {
    display: flex;
    align-items: center;
    gap: 4px;
}
span {
    cursor: grab;
    margin-right: auto;
    color: var(--el-text-color-secondary);
}
header {
    justify-content: space-between;
    margin-bottom: 6px;
}
p {
    color: var(--el-text-color-secondary);
}
.ont-step {
    margin-bottom: 12px;
}
.ont-dropping {
    border-color: var(--el-color-primary);
}
.ont-step .el-button {
    padding: 4px;
    margin: 0;
}
.ont-step .el-form-item {
    margin-bottom: 12px;
}
.ont-step .el-form-item:last-child {
    margin-bottom: 0;
}
</style>
