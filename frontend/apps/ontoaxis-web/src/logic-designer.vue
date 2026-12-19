<template>
    <function-designer
        :id="id"
        :register-leave-guard="registerLeaveGuard" />
</template>
<script lang="ts" setup>
import { provide } from 'vue'
import FunctionDesigner from '@ontoaxis/logic/designer'
import { logicObjectsKey } from '@ontoaxis/logic'
import { objectWorkshopBindings } from '@ontoaxis/object'

defineProps<{
    id: string
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const { listTypes, fetchDetail } = objectWorkshopBindings
provide(logicObjectsKey, { listTypes, fetchDetail })
</script>
