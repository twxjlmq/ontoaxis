<template>
    <el-button
        v-if="allowed"
        text
        bg
        :disabled="busy"
        @click="opened = true">
        <template #icon><ont-icon name="lucide:book-plus" /></template>
        沉淀为知识
    </el-button>
    <component
        v-if="opened && allowed"
        :is="tools.WikiCandidate"
        :key="sourceId"
        :fetch-models="fetchModels"
        :kind="kind"
        :source-id="sourceId"
        :initial-title="title"
        @close="opened = false" />
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import { fetchModels } from '../chat/api'
import { useTools } from './bindings'
defineProps<{
    kind: 'CHAT' | 'LOGIC' | 'ACTION'
    sourceId: string
    title?: string
    busy?: boolean
}>()
const { can, canOperate } = usePermissions()
const tools = useTools()
const allowed = computed(
    () => can('wiki:article:read') && canOperate('/wiki/articles', 'create')
)
const opened = ref(false)
</script>
