<template>
    <app-editor
        v-if="id || initial"
        :id="id"
        :initial="initial"
        :navigate="navigate"
        :register-leave-guard="registerLeaveGuard"
        @close="emit('close')"
        @saved="emit('saved', $event)" />
    <template-picker
        v-else
        @close="emit('close')"
        @create="initial = $event" />
</template>
<script lang="ts" setup>
import { shallowRef } from 'vue'
import type { Definition } from './api'
import AppEditor from './app-editor.vue'
import TemplatePicker from './template-picker.vue'

defineOptions({ name: 'WorkshopDesigner' })
defineProps<{
    id: string
    navigate: (path: string) => void
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{ close: []; saved: [id: string] }>()
const initial = shallowRef<Definition>()
</script>
