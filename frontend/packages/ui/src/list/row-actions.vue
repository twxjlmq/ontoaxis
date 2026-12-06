<template>
    <div class="ont-row-actions"><slot /></div>
</template>
<script lang="ts" setup>
defineOptions({ name: 'OntRowActions' })
</script>
<style scoped>
.ont-row-actions {
    display: inline-flex;
    align-items: center;
    gap: 12px;
    white-space: nowrap;
}
.ont-row-actions :slotted(button) {
    margin: 0;
}
</style>
