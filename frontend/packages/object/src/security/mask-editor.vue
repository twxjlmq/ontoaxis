<template>
    <ont-management-dialog
        title="配置字段脱敏"
        description="同一属性在所有规则中统一使用一种脱敏方式。"
        save-text="应用更改"
        :save-disabled="!selected.length || !valid"
        @save="save"
        @close="emit('close')">
        <el-form label-position="top">
            <el-form-item
                label="脱敏属性"
                required>
                <el-select
                    v-model="selected"
                    filterable
                    multiple
                    aria-label="批量脱敏属性"
                    placeholder="选择应用此模板的属性">
                    <el-option
                        v-for="p in properties"
                        :key="p.code"
                        :label="p.name + ' · ' + p.code"
                        :value="p.code" />
                </el-select>
            </el-form-item>
            <el-form-item
                label="脱敏方式"
                required>
                <el-select
                    v-model="kind"
                    aria-label="脱敏方式">
                    <el-option
                        v-for="(name, key) in labels"
                        :key="key"
                        :value="key"
                        :label="name" />
                </el-select>
            </el-form-item>
            <div
                v-if="custom"
                class="ont-retain">
                <el-form-item label="保留前几位">
                    <el-input-number
                        v-model="prefix"
                        :min="0"
                        :max="32"
                        :precision="0"
                        aria-label="保留前几位" />
                </el-form-item>
                <el-form-item label="保留后几位">
                    <el-input-number
                        v-model="suffix"
                        :min="0"
                        :max="32"
                        :precision="0"
                        aria-label="保留后几位" />
                </el-form-item>
                <el-form-item label="替换字符">
                    <el-input
                        v-model="symbol"
                        aria-label="替换字符"
                        maxlength="2" />
                </el-form-item>
            </div>
            <el-alert
                title="脱敏示例"
                :closable="false">
                {{ sample }}
            </el-alert>
        </el-form>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, computed } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElInputNumber,
    ElAlert,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import type { Property } from '../types/api'
import type { Mask } from './api'
import { labels, examples } from './rules'
const { initial } = defineProps<{ initial: Mask; properties: Property[] }>()
const emit = defineEmits<{ apply: [values: Mask[]]; close: [] }>()
const selected = ref([initial.property]),
    kind = ref(initial.kind),
    prefix = ref(initial.prefix),
    suffix = ref(initial.suffix),
    symbol = ref(initial.symbol)
const custom = computed(() => kind.value === 'CUSTOM')
const valid = computed(
    () =>
        !custom.value ||
        Boolean(
            symbol.value.trim() &&
            Array.from(symbol.value).length === 1 &&
            Number.isInteger(prefix.value) &&
            Number.isInteger(suffix.value)
        )
)
const sample = computed(() => {
    if (!custom.value) return examples[kind.value]
    if (!valid.value) return '请设置保留位数并输入一个替换字符。'
    const input = '13812345678',
        len = input.length - prefix.value - suffix.value
    return (
        input +
        ' → ' +
        (len <= 0
            ? symbol.value.repeat(6)
            : input.slice(0, prefix.value) +
              symbol.value.repeat(len) +
              input.slice(input.length - suffix.value))
    )
})
function save() {
    if (!valid.value) return
    emit(
        'apply',
        selected.value.map((property) => ({
            property,
            kind: kind.value,
            prefix: custom.value ? prefix.value : 0,
            suffix: custom.value ? suffix.value : 0,
            symbol: custom.value ? symbol.value : '*',
        }))
    )
}
</script>
<style scoped>
.ont-retain {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
}
</style>
