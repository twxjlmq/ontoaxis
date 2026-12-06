<template>
    <el-dialog
        :model-value="true"
        :title="title"
        :width="width"
        append-to-body
        align-center
        :close-on-click-modal="!busy"
        :close-on-press-escape="!busy"
        :show-close="!busy"
        header-class="ont-dialog-header"
        body-class="ont-dialog-body"
        footer-class="ont-dialog-footer"
        @close="emit('close')">
        <template #header="{ titleId }">
            <h2
                :id="titleId"
                class="ont-dialog-title">
                {{ title }}
            </h2>
            <p
                v-if="description"
                class="ont-dialog-description">
                {{ description }}
            </p>
        </template>
        <div class="ont-dialog-content"><slot /></div>
        <template #footer>
            <div class="ont-dialog-actions"><slot name="footer" /></div>
        </template>
    </el-dialog>
</template>
<script lang="ts" setup>
import { ElDialog } from 'element-plus'
defineOptions({ name: 'OntManagementDialog' })
withDefaults(
    defineProps<{
        title: string
        description?: string
        width?: string
        busy?: boolean
    }>(),
    { width: 'min(94vw, 600px)', busy: false }
)
const emit = defineEmits<{ close: [] }>()
</script>
<style src="./management-dialog.css"></style>
