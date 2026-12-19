<template>
    <rule-designer
        v-if="id !== undefined && registerLeaveGuard"
        :id="id"
        :register-leave-guard="registerLeaveGuard"
        v-bind="$attrs" />
    <automate-page
        v-else
        v-bind="$attrs" />
</template>

<script setup lang="ts">
import { provide } from 'vue'
import {
    AutomatePage,
    RuleDesigner,
    automationToolsKey,
} from '@ontoaxis/automation'
import { objectWorkshopBindings } from '@ontoaxis/object'

defineOptions({ inheritAttrs: false })
defineProps<{
    id?: string
    registerLeaveGuard?: (guard: () => Promise<boolean>) => void
}>()
provide(automationToolsKey, objectWorkshopBindings)
</script>
