<template>
    <ont-management-dialog
        title="全链路追踪"
        width="min(96vw,1400px)"
        @close="emit('close')">
        <div class="ont-execution-content">
            <el-skeleton
                v-if="loading"
                :rows="6"
                animated />
            <el-alert
                v-else-if="error"
                :title="error"
                type="error"
                :closable="false">
                <el-button
                    link
                    @click="load">
                    重试
                </el-button>
            </el-alert>
            <el-empty
                v-else-if="!trace?.spans.length"
                description="暂无可见的执行段" />
            <trace-waterfall
                v-else
                :trace="trace"
                :target="target"
                :span-id="spanId"
                @lineage="(kind, id) => emit('lineage', kind, id)"
                @inspect="detail = $event" />
        </div>
        <template #footer>
            <el-button
                :loading="loading"
                @click="load">
                <ont-icon name="lucide:refresh-cw" />
                刷新链路
            </el-button>
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
    <trace-dialog
        v-if="detail"
        :agent-id="detail.resourceId"
        :logic="detail.kind === 'AI_LOGIC'"
        :request-id="detail.requestId"
        @close="detail = undefined" />
</template>
<script setup lang="ts">
import { onScopeDispose, ref, shallowRef } from 'vue'
import { ElSkeleton, ElButton, ElAlert, ElEmpty } from 'element-plus'
import { OntManagementDialog, OntIcon } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import TraceDialog from '../studio/trace-dialog.vue'
import TraceWaterfall from './trace-waterfall.vue'
import {
    fetchExecutionTrace,
    type ExecutionTrace,
    type TraceTarget,
    type ExecutionSpan,
} from './api'
const { target, spanId } = defineProps<{
    target: TraceTarget
    spanId?: string
}>()
const emit = defineEmits<{ close: []; lineage: [kind: string, id: string] }>()
const detail = shallowRef<ExecutionSpan>()
const trace = shallowRef<ExecutionTrace>()
const error = ref('')
const loading = ref(false)
let request: AbortController | undefined
async function load() {
    request?.abort()
    request = new AbortController()
    const { signal } = request
    loading.value = true
    trace.value = undefined
    error.value = ''
    try {
        const result = await fetchExecutionTrace(target, signal)
        if (!signal.aborted) trace.value = result
    } catch (e) {
        if (!signal.aborted)
            error.value =
                e instanceof HttpError && e.status === 404
                    ? '未找到可访问的链路。历史请求可能未记录跨服务调用。'
                    : failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => request?.abort())
void load()
</script>
<style scoped>
.ont-execution-content {
    height: min(62dvh, 608px);
}
</style>
