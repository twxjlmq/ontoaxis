<template>
    <aip-observability
        v-if="route.query.traceId === undefined"
        :key="route.fullPath"
        :initial="scope"
        @lineage="open" />
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import AipObservability from '@ontoaxis/aip/observability'
import { validTraceId } from '@ontoaxis/aip'
const route = useRoute()
const router = useRouter()
// 先消费一次性的深链参数，避免 403 触发工作台刷新后重新打开已撤权的记录。
const initialId = ref<string>()
watch(
    () => route.query.traceId,
    (id) => {
        if (id === undefined) return
        initialId.value = validTraceId(id) ? id.toLowerCase() : undefined
        void router.replace({ query: { ...route.query, traceId: undefined } })
    },
    { immediate: true }
)
const scope = computed(() => {
    const { kind, resourceId, model } = route.query
    return {
        traceId: initialId.value,
        kind: kind === 'AGENT' || kind === 'AI_LOGIC' ? kind : '',
        resourceId:
            typeof resourceId === 'string' && resourceId.length <= 64
                ? resourceId
                : '',
        model: typeof model === 'string' && model.length <= 256 ? model : '',
    }
})
function open(kind: string, id: string) {
    const { href } = router.resolve({
        path: '/workflow-lineage',
        query: { kind, id },
    })
    openInternalRouteInNewTab(href)
}
</script>
