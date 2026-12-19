<template>
    <ont-management-dialog
        title="执行链路"
        description="按请求查看调用顺序、耗时和诊断信息"
        width="min(96vw,1150px)"
        @close="emit('close')">
        <agent-trace
            :agent-id="agentId"
            :logic="logic"
            :request-id="requestId" />
        <template #footer>
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ElButton } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import AgentTrace from './agent-trace.vue'
defineProps<{ agentId: string; requestId: string; logic?: boolean }>()
const emit = defineEmits<{ close: [] }>()
</script>
