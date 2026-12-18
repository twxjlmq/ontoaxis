<template>
    <el-form-item
        label="分区名称"
        required>
        <el-input
            :model-value="section.name"
            @update:model-value="rename"
            maxlength="100"
            placeholder="输入分区名称" />
    </el-form-item>
    <el-form-item label="显示方式">
        <el-radio-group
            :model-value="layout.mode"
            @change="changeMode">
            <el-radio-button value="INLINE">分区</el-radio-button>
            <el-radio-button value="DRAWER">抽屉</el-radio-button>
            <el-radio-button value="MODAL">弹窗</el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        v-if="!overlay"
        label="上级分区">
        <el-select
            :model-value="layout.parent || undefined"
            filterable
            clearable
            placeholder="页面顶层"
            @change="update({ parent: $event || '' })">
            <el-option
                v-for="entry in choices"
                :key="entry.section.id"
                :label="entry.section.name"
                :value="entry.section.id" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="layout.mode === 'DRAWER'"
        label="抽屉位置">
        <el-radio-group
            :model-value="layout.side"
            @change="update({ side: $event === 'LEFT' ? 'LEFT' : 'RIGHT' })">
            <el-radio-button value="LEFT">左侧</el-radio-button>
            <el-radio-button value="RIGHT">右侧</el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item label="布局列数">
        <el-radio-group
            :model-value="section.columns"
            @change="changeColumns">
            <el-radio-button
                v-for="n in 4"
                :key="n"
                :value="n">
                {{ n }}
            </el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        v-for="dimension in dimensions"
        :key="dimension.key"
        :label="dimension.label">
        <div class="ont-size">
            <el-select
                :aria-label="dimension.label + '模式'"
                :model-value="layout[dimension.key] ? 'fixed' : 'auto'"
                @change="
                    resize(
                        dimension.key,
                        $event === 'fixed' ? dimension.initial : 0
                    )
                ">
                <el-option
                    value="auto"
                    label="自适应" />
                <el-option
                    value="fixed"
                    label="固定" />
            </el-select>
            <el-input-number
                v-if="layout[dimension.key]"
                :aria-label="dimension.label + '像素'"
                :model-value="layout[dimension.key]"
                :min="120"
                :max="1600"
                :precision="0"
                :step="10"
                controls-position="right"
                @change="resize(dimension.key, $event ?? 0)">
                <template #suffix>px</template>
            </el-input-number>
        </div>
    </el-form-item>
    <el-form-item
        v-if="!overlay"
        label="折叠">
        <div class="ont-flags">
            <el-checkbox
                :model-value="layout.collapsible"
                @change="setCollapsible($event === true)">
                允许折叠
            </el-checkbox>
            <el-checkbox
                v-if="layout.collapsible && !layout.stateVariable"
                :model-value="layout.collapsed"
                @change="update({ collapsed: $event === true })">
                默认折叠
            </el-checkbox>
        </div>
    </el-form-item>
    <el-form-item label="条件可见性">
        <el-select
            :model-value="layout.visibleWhen || undefined"
            placeholder="始终可见"
            clearable
            filterable
            no-data-text="请先添加布尔变量"
            @change="update({ visibleWhen: $event || '' })">
            <el-option
                v-for="v in booleans"
                :key="v.id"
                :value="v.id"
                :label="v.name" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="overlay || layout.collapsible"
        :label="overlay ? '打开状态变量' : '折叠状态变量'">
        <el-select
            :model-value="layout.stateVariable || undefined"
            placeholder="选择可写布尔变量"
            clearable
            filterable
            no-data-text="请先添加可写布尔变量"
            @change="update({ stateVariable: $event || '', collapsed: false })">
            <el-option
                v-for="v in writable"
                :key="v.id"
                :value="v.id"
                :label="v.name" />
        </el-select>
    </el-form-item>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElCheckbox,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElOption,
    ElRadioButton,
    ElRadioGroup,
    ElSelect,
} from 'element-plus'
import type { Definition, Section, SectionLayout } from './api'
import { isWritable } from './events'
import {
    defaultLayout,
    isOverlay,
    parentChoices,
    type SectionNode,
} from './section-layout'

const { definition, rows } = defineProps<{
    definition: Definition
    rows: SectionNode[]
}>()
const section = defineModel<Section>({ required: true })
const layout = computed(() => section.value.layout ?? defaultLayout())
const overlay = computed(() => isOverlay(section.value))
const choices = computed(() => parentChoices(rows, section.value))
const booleans = computed(() =>
    definition.variables.filter((v) => v.kind === 'BOOLEAN')
)
const writable = computed(() =>
    booleans.value.filter((v) => isWritable(definition, v))
)
const dimensions = [
    { key: 'width', label: '宽度', initial: 480 },
    { key: 'height', label: '高度', initial: 360 },
] as const

function rename(name: string) {
    section.value = { ...section.value, name }
}
function changeColumns(value: unknown) {
    if (typeof value === 'number')
        section.value = { ...section.value, columns: value }
}
function update(changes: Partial<SectionLayout>) {
    section.value = {
        ...section.value,
        layout: { ...layout.value, ...changes },
    }
}
function changeMode(value: unknown) {
    if (value !== 'INLINE' && value !== 'DRAWER' && value !== 'MODAL') return
    update({
        mode: value,
        parent: '',
        collapsible: false,
        collapsed: false,
        stateVariable:
            value === 'INLINE' || layout.value.mode === 'INLINE'
                ? ''
                : layout.value.stateVariable,
    })
}
function setCollapsible(value: boolean) {
    update(
        value
            ? { collapsible: true }
            : { collapsible: false, collapsed: false, stateVariable: '' }
    )
}
function resize(key: 'width' | 'height', value: number) {
    update({ [key]: value })
}
</script>
<style scoped>
.ont-size,
.ont-flags {
    display: flex;
    gap: 8px;
    width: 100%;
}
.ont-size .el-input-number {
    flex: 1 0 142px;
}
.ont-flags .el-checkbox {
    margin: 0;
}
</style>
