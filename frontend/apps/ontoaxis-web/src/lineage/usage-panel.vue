<template>
    <aip-usage-summary
        v-if="can('aip:observability:read')"
        :scope="scope">
        <router-link
            :to="{ path: '/aip/observability', query: scope }"
            target="_blank"
            rel="noopener">
            查看执行历史与 Trace ↗
        </router-link>
    </aip-usage-summary>
</template>
<script setup lang="ts">
import { AipUsageSummary } from '@ontoaxis/aip'
import { computed } from 'vue'
import { usePermissions } from '@ontoaxis/ui'
import type { Resource } from './api'
const { resource } = defineProps<{ resource: Resource }>()
const { can } = usePermissions()
const scope = computed(() =>
    resource.kind === 'MODEL'
        ? { model: resource.id.slice(resource.id.indexOf('/') + 1) }
        : { kind: resource.kind, resourceId: resource.id }
)
</script>
