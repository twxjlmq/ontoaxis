<template>
    <section class="ont-embedded">
        <el-alert
            v-if="!allowed"
            type="warning"
            :closable="false"
            title="缺少运行此助手所需的权限。" />
        <el-alert
            v-else-if="error"
            type="error"
            :closable="false"
            :title="error">
            <el-button
                link
                @click="attempt++">
                重试
            </el-button>
        </el-alert>
        <agent-conversation
            v-else-if="definition"
            embedded
            :id="agentId"
            :release="release"
            :origin="origin"
            :definition="definition"
            :titles="titles"
            :disabled="false"
            @citation="citation"
            @set-change="setChange"
            @answer="emit('answer', $event)" />
        <el-skeleton
            v-else
            animated />
    </section>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { ElAlert, ElButton, ElSkeleton } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import AgentConversation from './agent-conversation.vue'
import { readPublished, type Definition } from './api'
import type { Request } from './run-api'
import { useSourceTitles } from './use-source-titles'
const props = defineProps<{
    agentId: string
    origin?: Request['origin']
    release: number
    variables: Record<string, string>
}>()
const emit = defineEmits<{
    answer: [value: string]
    setChange: [name: string, typeId: string, ids: string[]]
    citation: [id: string, release: number, page?: number]
}>()
function setChange(name: string, typeId: string, ids: string[]) {
    emit('setChange', name, typeId, ids)
}
function citation(id: string, release: number, page?: number) {
    emit('citation', id, release, page)
}
const source = shallowRef<Definition>(),
    error = ref(''),
    attempt = ref(0)
const { can } = usePermissions()
const titles = useSourceTitles(() => source.value?.references ?? [])
const allowed = computed(() =>
    [
        'aip:agent:read',
        'aip:agent:execute',
        'system:llm-provider:execute',
    ].every((p) => can(p))
)
const definition = computed(() => {
    if (!source.value) return
    return {
        ...source.value,
        variables: source.value.variables.map((v) =>
            v.visible &&
            v.kind === 'STRING' &&
            Object.hasOwn(props.variables, v.name)
                ? { ...v, value: props.variables[v.name] }
                : v
        ),
    }
})
watch(
    [() => props.agentId, () => props.release, allowed, attempt],
    async (_, __, cleanup) => {
        source.value = undefined
        error.value = ''
        if (!allowed.value) return
        const controller = new AbortController()
        cleanup(() => controller.abort())
        try {
            const d = await readPublished(
                props.agentId,
                props.release,
                controller.signal
            )
            if (controller.signal.aborted) return
            source.value = d
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-embedded {
    display: flex;
    min-height: 360px;
    height: 100%;
    min-width: 0;
    overflow: hidden;
}
</style>
