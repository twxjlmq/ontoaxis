<template>
    <el-alert
        :title="message"
        :type="type"
        :closable="false">
        <el-button
            link
            :disabled="false"
            @click="emit('retry')">
            <template #icon><ont-icon name="lucide:refresh-cw" /></template>
            重试
        </el-button>
    </el-alert>
</template>
<script setup lang="ts">
import { ElAlert, ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
const { message, type = 'error' } = defineProps<{
    message: string
    type?: 'warning' | 'error'
}>()
const emit = defineEmits<{ retry: [] }>()
</script>
