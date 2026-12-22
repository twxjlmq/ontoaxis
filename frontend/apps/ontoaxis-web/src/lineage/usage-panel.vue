<template>
    <aip-usage-summary
        v-if="can('aip:observability:read')"
        :scope="scope">
        <router-link
            :to="{ path: '/aip/observability', query: scope }"
            target="_blank"
            rel="noopener"
            @click.prevent="openObservability">
            查看执行历史与 Trace ↗
        </router-link>
    </aip-usage-summary>
</template>
<script setup lang="ts">
import { AipUsageSummary } from '@ontoaxis/aip'
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { usePermissions } from '@ontoaxis/ui'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import type { Resource } from './api'
const { resource } = defineProps<{ resource: Resource }>()
const { can } = usePermissions()
const router = useRouter()
const scope = computed(() =>
    resource.kind === 'MODEL'
        ? { model: resource.id.slice(resource.id.indexOf('/') + 1) }
        : { kind: resource.kind, resourceId: resource.id }
)
function openObservability() {
    openInternalRouteInNewTab(
        router.resolve({ path: '/aip/observability', query: scope.value }).href
    )
}
</script>
