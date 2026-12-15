<template>
    <el-tag
        round
        :type="enabled ? 'success' : 'info'"
        effect="light">
        {{ enabled ? '启用' : '停用' }}
    </el-tag>
</template>
<script lang="ts" setup>
import { ElTag } from 'element-plus'

defineOptions({ name: 'OntStatusTag' })
defineProps<{ enabled: boolean }>()
</script>
