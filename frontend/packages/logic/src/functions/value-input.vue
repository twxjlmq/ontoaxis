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
    <el-input
        v-else
        v-model="value"
        :type="
            type === 'DATE'
                ? 'date'
                : type.endsWith('_LIST')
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
}
</script>
