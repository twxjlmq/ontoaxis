<template>
    <el-button
        v-if="allowed && candidates.length"
        text
        @click="opened = true">
        <ont-icon name="lucide:replace" />
        替换模型
    </el-button>
    <replacement-dialog
        v-if="opened && allowed"
        :functions="candidates"
        :source-id="selectedModel?.id"
        @close="opened = false" />
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import { aiLogicPath } from '@ontoaxis/aip'
import type { Resource } from './api'
import ReplacementDialog from './replacement-dialog.vue'

const { resources, visibleResources = [] } = defineProps<{
    resources: Resource[]
    visibleResources?: Resource[]
}>()
const { can, canOperate } = usePermissions()
const allowed = computed(
    () =>
        can('aip:logic:read') &&
        can('system:llm-provider:execute') &&
        canOperate(aiLogicPath, 'update')
)
const opened = ref(false)
const selectedModel = computed(() => {
    const models = resources.filter((r) => r.kind === 'MODEL')
    return models.length === 1 ? models[0] : undefined
})
// 选中函数时严格按选择范围。单选模型时，只展示画布上直接使用该模型的函数。
const candidates = computed(() => {
    const chosen = resources.filter((r) => r.kind === 'AI_LOGIC')
    if (chosen.length || !selectedModel.value) return chosen
    return visibleResources.filter(
        (r) =>
            r.kind === 'AI_LOGIC' &&
            r.inputs.some(
                (input) =>
                    input.kind === 'MODEL' &&
                    input.id === selectedModel.value?.id
            )
    )
})
</script>
