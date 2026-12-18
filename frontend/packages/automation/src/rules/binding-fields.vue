<template>
    <el-form-item
        v-for="p in fields"
        :key="p.code"
        :required="p.required"
        :label="p.name + (p.type ? ' · ' + p.type : '')">
        <div class="ont-binding">
            <el-select
                :model-value="source(p.code)"
                :aria-label="p.name + ' 参数来源'"
                @change="setSource(p.code, $event)">
                <el-option
                    v-if="!p.required"
                    label="使用动作默认值"
                    value="DEFAULT" />
                <el-option
                    label="常量"
                    value="VALUE" />
                <el-option
                    label="事件标识"
                    value="$id" />
                <el-option
                    label="事件版本"
                    value="$version" />
                <el-option
                    v-if="d.schedule"
                    label="计划时间（UTC）"
                    value="$time" />
                <el-option
                    v-if="d.triggerType === 'OBJECT_SET'"
                    label="满足条件的对象数量"
                    value="$count" />
                <el-option
                    v-for="f in previous"
                    :key="f.key"
                    :label="'Logic 函数结果 · ' + f.label"
                    :value="'$step.' + f.key" />
                <el-option
                    v-if="invalid(bindings[p.code])"
                    label="前序步骤已失效，请重新选择"
                    disabled
                    :value="bindings[p.code]" />
                <el-option
                    v-if="attributes.length"
                    label="对象属性"
                    value="FIELD" />
            </el-select>
            <el-input
                v-if="source(p.code) === 'VALUE'"
                :model-value="literal(p.code)"
                :aria-label="p.name + ' 常量'"
                placeholder="请输入常量"
                :maxlength="action ? 4000 : 8192"
                @update:model-value="
                    set(p.code, $event.startsWith('$') ? '$' + $event : $event)
                " />
            <el-select
                v-if="source(p.code) === 'FIELD'"
                filterable
                :model-value="bindings[p.code].slice(7) || undefined"
                :aria-label="p.name + ' 来源属性'"
                placeholder="选择属性"
                @change="set(p.code, '$field.' + $event)">
                <el-option
                    v-for="f in attributes"
                    :key="f.code"
                    :value="f.code"
                    :label="f.name + ' · ' + f.code" />
            </el-select>
        </div>
    </el-form-item>
</template>
<script setup lang="ts">
import { ElFormItem, ElInput, ElSelect, ElOption } from 'element-plus'
import type { References, priorFunctions } from './rule-state'
import type { Definition, fetchFunction } from './api'
const { previous } = defineProps<{
    fields: Awaited<ReturnType<typeof fetchFunction>>['inputs']
    attributes: NonNullable<References['source']['data']>['fields']
    previous: ReturnType<typeof priorFunctions>
    d: Definition
    action?: boolean
}>()
const bindings = defineModel<Record<string, string>>({ required: true })
function invalid(value: string | undefined) {
    return (
        typeof value === 'string' &&
        value.startsWith('$step.') &&
        !previous.some((f) => f.key === value.slice(6))
    )
}
function source(code: string) {
    if (!Object.hasOwn(bindings.value, code)) return 'DEFAULT'
    const value = bindings.value[code]
    if (value.startsWith('$field.')) return 'FIELD'
    return value.startsWith('$step.') ||
        ['$id', '$version', '$count', '$time'].includes(value)
        ? value
        : 'VALUE'
}
function literal(code: string) {
    const value = bindings.value[code]
    return value.startsWith('$$') ? value.slice(1) : value
}
function set(code: string, value: string) {
    bindings.value = { ...bindings.value, [code]: value }
}
function setSource(code: string, value: string) {
    if (value === 'DEFAULT') {
        const next = { ...bindings.value }
        delete next[code]
        bindings.value = next
    } else
        set(
            code,
            value === 'FIELD' ? '$field.' : value === 'VALUE' ? '' : value
        )
}
</script>
<style scoped>
.ont-binding {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    width: 100%;
}
.ont-binding > * {
    min-width: min(160px, 100%);
    flex: 1;
}
</style>
