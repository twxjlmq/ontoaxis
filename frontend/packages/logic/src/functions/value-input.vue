<template>
    <el-select
        v-if="type === 'BOOLEAN'"
        v-model="value"
        :aria-label="label"
        placeholder="选择布尔值">
        <el-option
            label="是 · true"
            value="true" />
        <el-option
            label="否 · false"
            value="false" />
    </el-select>
    <template v-else-if="type === 'OBJECT_SET'">
        <el-input
            :aria-label="label"
            v-model="value"
            clearable
            maxlength="128"
            placeholder="搜索对象（可选）" />
        <small>留空时使用该类型的全部可见对象。</small>
    </template>
    <el-input
        v-else
        v-model="value"
        :type="
            type === 'DATE'
                ? 'date'
                : type.endsWith('_LIST') || type.startsWith('AGGREGATION_')
                  ? 'textarea'
                  : 'text'
        "
        :autosize="{ minRows: 2, maxRows: 6 }"
        :aria-label="label"
        :maxlength="8192"
        :placeholder="hints[type] ?? '输入文本'" />
</template>
<script lang="ts" setup>
import { ElInput, ElSelect, ElOption } from 'element-plus'
defineProps<{ type: string; label: string }>()
const value = defineModel<string>()
const hints: Record<string, string> = {
    NUMBER: '输入十进制数字',
    DATE: 'YYYY-MM-DD',
    STRING_LIST: '["北京","上海"]',
    NUMBER_LIST: '[1, 2, 3]',
    AGGREGATION_2D: '[{"keys":["一月"],"value":"12"}]',
    AGGREGATION_3D: '[{"keys":["一月","华东"],"value":"12"}]',
}
</script>
