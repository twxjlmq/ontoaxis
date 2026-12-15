<template>
    <ont-management-dialog
        :title="title"
        width="min(94vw, 440px)"
        @close="emit('close')">
        <el-alert
            :title="message"
            type="warning"
            :closable="false"
            show-icon />
        <template #footer>
            <el-button @click="emit('close')">
                <template #icon><ont-icon :name="cancelIcon" /></template>
                {{ cancelText }}
            </el-button>
            <el-button
                type="primary"
                @click="emit('confirm')">
                <template #icon><ont-icon :name="confirmIcon" /></template>
                {{ confirmText }}
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ElAlert, ElButton } from 'element-plus'
import OntIcon from '../icon.vue'
import OntManagementDialog from './management-dialog.vue'

defineOptions({ name: 'OntConfirmDialog' })
withDefaults(
    defineProps<{
        title: string
        message: string
        confirmIcon: string
        confirmText?: string
        cancelIcon?: string
        cancelText?: string
    }>(),
    { confirmText: '确定', cancelIcon: 'lucide:x', cancelText: '取消' }
)
const emit = defineEmits<{ close: []; confirm: [] }>()
</script>
