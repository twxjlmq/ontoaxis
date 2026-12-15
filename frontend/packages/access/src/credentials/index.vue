<template>
    <credential-list
        :key="machine ? 'applications' : 'tokens'"
        :machine="machine"
        :administrator="administrator" />
</template>
<script lang="ts" setup>
import CredentialList from './list.vue'
defineProps<{ machine?: boolean; administrator?: boolean }>()
</script>
