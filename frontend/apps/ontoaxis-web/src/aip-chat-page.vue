<template>
    <aip-logic
        v-if="logic && !evalLink"
        :register-leave-guard="onBeforeRouteLeave" />
    <aip-evals
        v-else-if="evals || evalLink"
        :key="evalLink?.run"
        :initial="evalLink"
        :logic-only="logic"
        :register-leave-guard="onBeforeRouteLeave" />
    <aip-agents
        v-else-if="studio"
        :register-leave-guard="onBeforeRouteLeave"
        @handoff="openChat" />
    <aip-chat
        v-else
        :handoff="transfer"
        @consumed="transfer = undefined" />
</template>

<script lang="ts">
// 切换页面时工作区可能重建组件。仅暂存本次转交，历史条目只含随机标识。
const pending = shallowRef<{ key: string; data: AgentHandoff }>()
</script>

<script setup lang="ts">
import { computed, provide, shallowRef, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { WikiCandidate } from '@ontoaxis/wiki'
import {
    AipAgents,
    AipLogic,
    AipEvals,
    AipChat,
    aipToolsKey,
    type AgentHandoff,
} from '@ontoaxis/aip'
import { objectWorkshopBindings } from '@ontoaxis/object'
import { logicWorkshopBindings, logicGraderBindings } from '@ontoaxis/logic'
import { openDesigner } from './router/designer'

const props = defineProps<{
    evals?: boolean
    studio?: boolean
    logic?: boolean
}>()
const router = useRouter()
const route = useRoute()
// 血缘只传资源与运行标识，详情仍经本人有权访问的评估接口获取。
const evalLink = computed(() => {
    const { kind, id, run, release } = route.query
    if (
        props.evals &&
        kind === 'EVAL_SUITE' &&
        typeof id === 'string' &&
        /^[a-zA-Z0-9_-]{1,100}$/.test(id) &&
        typeof run === 'string' &&
        /^[a-zA-Z0-9_-]{1,100}$/.test(run)
    )
        return { id, run, release: 0 }
    return ((props.logic && kind === 'AI_LOGIC') ||
        (props.evals && kind === 'AGENT')) &&
        typeof id === 'string' &&
        /^[a-zA-Z0-9_-]{1,100}$/.test(id) &&
        typeof run === 'string' &&
        run &&
        typeof release === 'string' &&
        Number.isSafeInteger(Number(release)) &&
        Number(release) > 0
        ? { id, run, release: Number(release) }
        : undefined
})
const transfer = shallowRef<AgentHandoff>()
watch(
    () => props.studio,
    (studio) => {
        if (
            !studio &&
            pending.value &&
            window.history.state?.agentTransfer === pending.value.key
        ) {
            transfer.value = pending.value.data
            pending.value = undefined
        }
    },
    { immediate: true }
)
async function openChat(data: AgentHandoff) {
    const key = crypto.randomUUID()
    pending.value = { key, data }
    function expire() {
        if (pending.value?.key === key) pending.value = undefined
    }
    window.setTimeout(expire, 15000)
    const failure = await router.push({
        name: 'aip.chat',
        state: { agentTransfer: key },
    })
    if (failure) expire()
}

provide(aipToolsKey, {
    ...objectWorkshopBindings,
    ...logicWorkshopBindings,
    graderDesigner: {
        ...logicGraderBindings,
        open: (id) => openDesigner(router, 'logic.designer', id),
    },
    WikiCandidate,
})
</script>
