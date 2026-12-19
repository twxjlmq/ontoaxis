<template>
    <workshop-designer
        v-if="id !== undefined && registerLeaveGuard"
        v-bind="$attrs"
        :id="id"
        :navigate="navigate"
        :register-leave-guard="registerLeaveGuard" />
    <workshop-apps
        v-else
        v-bind="$attrs"
        :key="runId ?? 'list'"
        :run-id="runId"
        :navigate="navigate" />
</template>

<script setup lang="ts">
import { provide, defineAsyncComponent } from 'vue'
import { aipToolsKey, studioAgents, studioInputs } from '@ontoaxis/aip'
import { WikiCandidate } from '@ontoaxis/wiki'
import { useRouter } from 'vue-router'
import {
    WorkshopApps,
    WorkshopDesigner,
    workshopRuntimeKey,
} from '@ontoaxis/workshop'
import { objectWorkshopBindings } from '@ontoaxis/object'
import { logicWorkshopBindings } from '@ontoaxis/logic'

defineOptions({ inheritAttrs: false })
defineProps<{
    id?: string
    runId?: string
    registerLeaveGuard?: (guard: () => Promise<boolean>) => void
}>()
const router = useRouter()
provide(aipToolsKey, {
    ...objectWorkshopBindings,
    ...logicWorkshopBindings,
    WikiCandidate,
})
provide(workshopRuntimeKey, {
    StudioChat: defineAsyncComponent(() => import('@ontoaxis/aip/studio-chat')),
    studioAgents,
    studioInputs,
    openCitation(id, release, pdfPage) {
        void router.push({
            path: '/wiki/articles',
            query: { id, release, pdfPage },
        })
    },
    ...objectWorkshopBindings,
    ...logicWorkshopBindings,
})

function navigate(path: string) {
    void router.push(path)
}
</script>
