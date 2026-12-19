<template>
    <section
        class="ont-summary"
        aria-label="近七天执行概况">
        <strong>近 7 天执行概况</strong>
        <el-skeleton
            v-if="loading"
            :rows="1"
            animated />
        <span v-else-if="error">{{ error }}</span>
        <template v-else-if="summary">
            <span>
                执行 {{ summary.executions }} · 失败 {{ summary.failures }}
            </span>
            <span>
                模型请求 {{ summary.calls }} · Token {{ tokens(summary) }}
            </span>
            <span v-if="summary.p95Ms >= 0">
                P95 耗时 {{ summary.p95Ms }} ms
            </span>
        </template>
        <small v-if="scope.model">按模型名称统计，包含同名服务商模型。</small>
        <slot />
    </section>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElSkeleton } from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { executions, tokens, type Bucket, type Scope } from './api'
const { scope } = defineProps<{ scope: Scope }>()
const summary = ref<Bucket>(),
    loading = ref(false),
    error = ref('')
watch(
    () => scope,
    async (filter, _, onCleanup) => {
        const controller = new AbortController()
        onCleanup(() => controller.abort())
        loading.value = true
        error.value = ''
        summary.value = undefined
        try {
            const data = await executions(filter, 1, controller.signal, 1)
            if (!controller.signal.aborted) summary.value = data.summary
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-summary {
    display: grid;
    gap: 6px;
    padding: 12px 0;
    font-size: 13px;
    color: var(--el-text-color-regular);
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-summary strong {
    color: var(--el-text-color-primary);
}
</style>
