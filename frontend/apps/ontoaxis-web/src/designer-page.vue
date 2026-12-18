<template>
    <router-view
        v-if="id || canOperate(listPath, 'create')"
        :id="id"
        :register-leave-guard="onBeforeRouteLeave"
        @saved="handleSaved"
        @close="closeDesigner(router, listPath)" />
    <el-empty
        v-else
        description="没有新建权限">
        <el-button @click="closeDesigner(router, listPath)">返回列表</el-button>
    </el-empty>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { RouterView, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElButton, ElEmpty } from 'element-plus'
import { notifyListChange, usePermissions } from '@ontoaxis/ui'
import { closeDesigner } from './router/designer'

const { listPath } = defineProps<{ listPath: string }>()
const router = useRouter()
const route = useRoute()
const { canOperate } = usePermissions()
const id = computed(() => String(route.params.id ?? ''))

function handleSaved(savedId: string) {
    if (!id.value)
        void router.replace({ name: route.name, params: { id: savedId } })
    notifyListChange(listPath)
}
</script>
