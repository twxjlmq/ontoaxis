<template>
    <el-config-provider size="small">
        <flow-editor
            v-if="flow"
            :initial="flow"
            :register-leave-guard="registerLeaveGuard"
            @close="emit('close')"
            @saved="emit('saved', $event)"
            @dataset="emit('dataset', $event)" />
        <el-skeleton
            v-else-if="loading"
            animated />
        <el-result
            v-else
            icon="warning"
            title="管道读取失败"
            :sub-title="error">
            <template #extra>
                <el-button @click="emit('close')">返回管道列表</el-button>
                <el-button
                    type="primary"
                    @click="load">
                    重新加载
                </el-button>
            </template>
        </el-result>
    </el-config-provider>
</template>
<script lang="ts" setup>
import { shallowRef } from 'vue'
import { ElButton, ElConfigProvider, ElResult, ElSkeleton } from 'element-plus'
import { fetchFlow, type Flow } from './api'
import FlowEditor from './editor.vue'
import { useFlowRequest } from './use-flow-request'

defineOptions({ name: 'PipelineDesigner' })
const { id } = defineProps<{
    id: string
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{
    close: []
    saved: [id: string]
    dataset: [id: string]
}>()
const flow = shallowRef<Flow>()
const { loading, error, requestLatest } = useFlowRequest()
async function load() {
    flow.value = await requestLatest((signal) => fetchFlow(id, signal))
}
if (id) void load()
else
    flow.value = {
        id: '',
        version: 0,
        publishedVersion: 0,
        name: '',
        description: '',
        nodes: [],
    }
</script>
