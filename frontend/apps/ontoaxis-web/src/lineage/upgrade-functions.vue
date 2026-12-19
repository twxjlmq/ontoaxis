<template>
    <el-button
        v-if="targets.length"
        text
        @click="opened = true">
        <ont-icon name="lucide:arrow-up-circle" />
        更新资源
    </el-button>
    <upgrade-panel
        v-if="opened && targets.length"
        :resources="targets"
        :functions="functions"
        :can-upgrade="upgrade"
        :can-publish="publish"
        @close="close" />
</template>
<script setup lang="ts">
import { computed, defineAsyncComponent, ref } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import type { Resource } from './api'
const UpgradePanel = defineAsyncComponent(() => import('./upgrade-panel.vue'))
const { resources, visibleResources } = defineProps<{
    resources: Resource[]
    visibleResources: Resource[]
}>()
const emit = defineEmits<{ updated: [] }>()
const opened = ref(false)
const { can, canOperate } = usePermissions()
function upgrade(kind: string) {
    if (!can('logic:function:read')) return false
    return kind === 'WORKSHOP'
        ? can('workshop:app:read') && canOperate('/workshop/apps', 'update')
        : kind === 'AUTOMATION' &&
              can('automation:rule:read') &&
              canOperate('/automation/rules', 'update')
}
const publish = computed(
    () => can('workshop:app:read') && canOperate('/workshop/apps', 'publish')
)
const functions = computed(() =>
    resources.filter((r) => r.kind === 'FUNCTION').map((r) => r.id)
)
const targets = computed(() => {
    const selected = resources.filter(
        (r) => r.kind === 'AUTOMATION' || r.kind === 'WORKSHOP'
    )
    const rows = selected.length
        ? selected
        : visibleResources.filter((r) =>
              r.inputs.some(
                  (input) =>
                      input.kind === 'FUNCTION' &&
                      functions.value.includes(input.id)
              )
          )
    return rows.filter(
        (r) => upgrade(r.kind) || (r.kind === 'WORKSHOP' && publish.value)
    )
})
function close(changed: boolean) {
    opened.value = false
    if (changed) emit('updated')
}
</script>
