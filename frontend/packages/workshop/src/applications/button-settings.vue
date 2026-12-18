<template>
    <header>
        <strong>按钮</strong>
        <el-button
            type="primary"
            text
            :disabled="buttons.length >= 12"
            @click="add">
            <template #icon><ont-icon name="lucide:plus" /></template>
            添加按钮
        </el-button>
    </header>
    <div class="ont-buttons">
        <div
            class="ont-button"
            v-for="(button, index) in buttons"
            :key="keyFor(button)"
            :class="{ 'is-active': button === active }">
            <el-button
                text
                class="ont-label"
                :aria-pressed="button === active"
                @click="selected = button">
                {{ button.label || '未命名' }} · {{ button.events.length }}
            </el-button>
            <el-button
                text
                aria-label="上移按钮"
                :disabled="!index"
                @click="move(buttons, button, -1)">
                <ont-icon name="lucide:arrow-up" />
            </el-button>
            <el-button
                text
                aria-label="下移按钮"
                :disabled="index === buttons.length - 1"
                @click="move(buttons, button, 1)">
                <ont-icon name="lucide:arrow-down" />
            </el-button>
            <el-button
                type="danger"
                text
                aria-label="移除按钮"
                @click="buttons.splice(index, 1)">
                <ont-icon name="lucide:trash" />
            </el-button>
        </div>
    </div>
    <template v-if="active">
        <el-form-item
            required
            label="按钮文字">
            <el-input
                v-model="active.label"
                maxlength="60"
                placeholder="输入按钮文字" />
        </el-form-item>
        <el-form-item label="样式">
            <el-radio-group v-model="active.style">
                <el-radio-button value="PRIMARY">主要</el-radio-button>
                <el-radio-button value="DEFAULT">默认</el-radio-button>
                <el-radio-button value="DANGER">危险</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item label="禁用条件">
            <el-select
                v-model="active.disabledWhen"
                filterable
                clearable
                :value-on-clear="''"
                placeholder="始终启用"
                no-data-text="请先添加布尔变量">
                <el-option
                    v-for="v in booleans"
                    :key="v.id"
                    :label="v.name + ' 为真'"
                    :value="v.id" />
            </el-select>
        </el-form-item>
        <event-editor
            :key="keyFor(active)"
            v-model="active.events"
            :definition="definition"
            kind="BUTTON_GROUP" />
    </template>
</template>
<script lang="ts" setup>
import { computed, shallowRef } from 'vue'
import {
    ElFormItem,
    ElSelect,
    ElOption,
    ElRadioGroup,
    ElRadioButton,
    ElInput,
    ElButton,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Widget, WidgetButton, Definition } from './api'
import { move, newId } from './layout'
import { newButton } from './widget-library'
import EventEditor from './event-editor.vue'

const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const buttons = computed(() => widget.value.buttons ?? [])
const selected = shallowRef<WidgetButton>()
const active = computed(
    () => buttons.value.find((b) => b === selected.value) ?? buttons.value[0]
)
const booleans = computed(() =>
    definition.variables.filter((v) => v.kind === 'BOOLEAN')
)
const keys = new WeakMap<WidgetButton, string>()
function keyFor(button: WidgetButton) {
    const key = keys.get(button) ?? newId()
    keys.set(button, key)
    return key
}
function add() {
    if (buttons.value.length >= 12) return
    let index = buttons.value.length + 1
    let button = newButton(index)
    while (buttons.value.some((b) => b.label === button.label))
        button = newButton(++index)
    widget.value.buttons = [...buttons.value, button]
    selected.value = buttons.value.at(-1)
}
</script>
<style scoped>
header,
.ont-button {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.ont-buttons {
    margin-bottom: 16px;
}
.ont-button {
    border-radius: var(--el-border-radius-base);
}
.is-active {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
.ont-button .el-button {
    padding: 4px;
    margin: 0;
}
.ont-button .ont-label {
    flex: 1;
    min-width: 0;
    overflow: hidden;
    justify-content: flex-start;
    color: inherit;
}
</style>
