<template>
    <span
        v-if="active"
        class="ont-sync-spinner"
        role="status"
        aria-label="正在同步对象数据"
        title="正在同步对象数据">
        <ont-icon name="lucide:loader-circle" />
    </span>
</template>
<script setup lang="ts">
import { OntIcon } from '@ontoaxis/ui'
defineProps<{ active?: boolean }>()
</script>
<style scoped>
.ont-sync-spinner {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex: 0 0 auto;
    color: var(--el-color-primary);
    font-size: 16px;
    animation: ont-sync-spin 1s linear infinite;
}
@keyframes ont-sync-spin {
    to {
        transform: rotate(360deg);
    }
}
@media (prefers-reduced-motion: reduce) {
    .ont-sync-spinner {
        animation-duration: 2.4s;
    }
}
</style>
