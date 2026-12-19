<template>
    <el-select
        v-if="
            property.type === 'BOOLEAN' ||
            (property.type === 'ENUM' && property.options.length)
        "
        :model-value="value || undefined"
        clearable
        :aria-label="property.name"
        placeholder="请选择"
        @change="update">
        <el-option
            v-for="option in options"
            :key="option.value"
            :value="option.value"
            :label="option.name" />
    </el-select>
    <el-date-picker
        v-else-if="property.type === 'DATE'"
        :model-value="value"
        type="date"
        value-format="YYYY-MM-DD"
        :aria-label="property.name"
        @update:model-value="update" />
    <el-date-picker
        v-else-if="property.type === 'DATETIME'"
        :model-value="value"
        type="datetime"
        value-format="YYYY-MM-DDTHH:mm:ss"
        :aria-label="property.name"
        @update:model-value="update" />
    <resource-select
        v-else-if="property.type === 'REFERENCE' && property.referenceTypeId"
        :key="property.referenceTypeId"
        :placeholder="'选择' + property.name"
        :value="value || ''"
        :label="referenceName || value"
        :query="referenceChoices"
        @change="selectReference" />
    <el-input
        v-else
        v-model="value"
        clearable
        :aria-label="property.name"
        :placeholder="
            property.type === 'REFERENCE'
                ? '输入关联对象的业务主键'
                : '输入' + types[property.type]
        "
        :inputmode="
            property.type === 'INTEGER' || property.type === 'DECIMAL'
                ? 'decimal'
                : 'text'
        " />
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElInput, ElSelect, ElOption, ElDatePicker } from 'element-plus'
import type { Property } from '../types/api'
import { types } from '../types/rules'
import ResourceSelect from './resource-select.vue'
import { instanceChoices } from './choices'
const { property } = defineProps<{ property: Property }>()
const value = defineModel<string>()
const referenceName = ref('')
const options = computed(() =>
    property.type === 'BOOLEAN'
        ? [
              { name: '是', value: 'true' },
              { name: '否', value: 'false' },
          ]
        : property.options.map((v) => ({ name: v, value: v }))
)
function update(v: string | null | undefined) {
    value.value = v ?? ''
}
async function referenceChoices(q: string, p: number, s: AbortSignal) {
    const r = await instanceChoices(property.referenceTypeId)(q, p, s)
    return {
        ...r,
        items: r.items.map((item) => ({
            id: item.businessKey,
            name: item.name,
        })),
    }
}
function selectReference(item?: { name: string; id: string }) {
    referenceName.value = item?.name ?? ''
    update(item?.id)
}
</script>
