<template>
    <section
        class="ont-output-fields"
        aria-label="输出字段">
        <div class="heading">
            <strong>输出字段 · {{ rows.length }}</strong>
            <el-button
                v-if="editable"
                link
                type="primary"
                :disabled="rows.length >= 50"
                @click="add">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加字段
            </el-button>
        </div>
        <div class="heading">
            <span>
                {{
                    mapping?.length ? '仅输出以下字段' : '默认跟随上游全部字段'
                }}
            </span>
            <el-button
                v-if="editable && mapping?.length"
                link
                type="primary"
                title="取消自定义映射，恢复上游全部字段和原名"
                @click="emit('change', [])">
                <template #icon><ont-icon name="lucide:rotate-ccw" /></template>
                恢复全部
            </el-button>
        </div>
        <div class="columns">
            <span>上游字段</span>
            <span>输出名称</span>
        </div>
        <div
            v-for="(row, index) in rows"
            ref="fieldRows"
            :key="index"
            class="columns">
            <el-select
                :disabled="!editable"
                :model-value="row.from"
                :aria-label="'上游字段 ' + (index + 1)"
                :title="row.from"
                placeholder="选择字段"
                filterable
                :persistent="false"
                @change="setSource(index, $event)">
                <field-options :fields="fields" />
            </el-select>
            <el-input
                :disabled="!editable"
                :model-value="row.to"
                :aria-label="'输出名称 ' + (index + 1)"
                :title="row.to"
                placeholder="输出名称"
                maxlength="128"
                @update:model-value="update(index, { ...row, to: $event })" />
            <el-button
                v-if="editable"
                link
                :disabled="rows.length === 1"
                :aria-label="'删除输出字段 ' + (index + 1)"
                :title="
                    rows.length === 1 ? '至少保留一个输出字段' : '删除输出字段'
                "
                @click="
                    emit(
                        'change',
                        rows.filter((_, i) => i !== index)
                    )
                ">
                <ont-icon name="lucide:trash" />
            </el-button>
            <small
                v-if="row.from && fields.length"
                :class="{ missing: !types.has(row.from) }">
                {{ types.get(row.from) ?? '上游字段已失效，请重新选择' }}
            </small>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, nextTick, useTemplateRef } from 'vue'
import { ElSelect, ElButton, ElInput } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Rule, Field } from './api'
import FieldOptions from './field-options.vue'

type Mapping = NonNullable<Rule['mapping']>
const { fields, mapping, editable } = defineProps<{
    fields: Pick<Field, 'name' | 'type'>[]
    mapping?: Mapping
    editable: boolean
}>()
const emit = defineEmits<{ change: [mapping: Mapping] }>()
const types = computed(() => new Map(fields.map((f) => [f.name, f.type])))
// 首次编辑才固定列清单，打开侧栏不会把管道标记为已修改。
const rows = computed(() =>
    mapping?.length
        ? mapping
        : fields.map(({ name }) => ({ from: name, to: name }))
)

function update(index: number, value: Mapping[number]) {
    const next = [...rows.value]
    next[index] = value
    emit('change', next)
}

function setSource(index: number, from: string) {
    const row = rows.value[index]
    const to = !row.to || row.to === row.from ? from : row.to
    update(index, { from, to })
}

const fieldRows = useTemplateRef<HTMLElement[]>('fieldRows')
async function add() {
    const used = new Set(rows.value.map((row) => row.from))
    const from = fields.find((field) => !used.has(field.name))?.name ?? ''
    update(rows.value.length, { from, to: from })
    await nextTick()
    fieldRows.value?.at(-1)?.scrollIntoView({ block: 'nearest' })
}
</script>
<style scoped>
.ont-output-fields {
    display: grid;
    gap: 10px;
    font-size: 14px;
}
.heading {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
.columns {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) 20px;
    align-items: center;
    gap: 3px 6px;
}
.heading > span,
small,
.columns > span {
    margin: 0;
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
small {
    grid-column: 1 / -1;
    overflow-wrap: anywhere;
}
.missing {
    color: var(--el-color-danger);
}
</style>
