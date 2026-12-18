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
import { provide } from 'vue'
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
provide(workshopRuntimeKey, {
    ...objectWorkshopBindings,
    ...logicWorkshopBindings,
})

function navigate(path: string) {
    void router.push(path)
}
</script>
