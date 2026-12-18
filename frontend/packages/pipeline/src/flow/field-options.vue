<template>
    <el-option
        v-for="field in fields"
        :key="field.name"
        :value="field.name"
        :label="field.name">
        {{ field.name }} · {{ field.type }}
    </el-option>
</template>
<script setup lang="ts">
import { ElOption } from 'element-plus'
import type { Field } from './api'

defineProps<{ fields: Pick<Field, 'name' | 'type'>[] }>()
</script>
