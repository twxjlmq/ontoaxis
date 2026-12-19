<template>
    <el-alert
        v-if="!available"
        :closable="false"
        type="warning"
        :title="'缺少' + subjects[kind] + '目录的读取权限，请联系管理员。'" />
    <template v-else-if="kind === 'DEPARTMENT'">
        <el-tree-select
            :key="generation"
            lazy
            :load="children"
            check-strictly
            node-key="id"
            :props="{ label: 'name', isLeaf: 'leaf' }"
            :cache-data="selection ? [selection] : []"
            :model-value="selection?.id"
            aria-label="选择部门"
            placeholder="选择部门"
            @change="choose" />
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="retry">
                重试
            </el-button>
        </el-alert>
    </template>
    <resource-select
        v-else
        :key="kind"
        :value="selection?.id ?? ''"
        :label="selection?.name"
        :paged-only="kind === 'APPLICATION'"
        :placeholder="'选择' + subjects[kind]"
        :query="subjectChoices(kind)"
        @change="emit('change', $event)" />
</template>
<script lang="ts" setup>
import { computed, onScopeDispose, ref } from 'vue'
import {
    ElTreeSelect,
    ElAlert,
    ElButton,
    type LoadFunction,
} from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import ResourceSelect from '../actions/resource-select.vue'
import { subjectChoices, fetchDepartments, type Choice } from './api'
import { subjects } from './rules'
const { kind, selection } = defineProps<{ kind: string; selection?: Choice }>()
const emit = defineEmits<{ change: [item?: Choice] }>()
const { can } = usePermissions()
const available = computed(() =>
    can(
        kind === 'ROLE'
            ? 'system:role:read'
            : kind === 'APPLICATION'
              ? 'system:machine-application:read'
              : 'system:directory:read'
    )
)
const names = new Map<string, string>()
const error = ref(''),
    generation = ref(0)
let controller = new AbortController()
function retry() {
    controller.abort()
    controller = new AbortController()
    generation.value++
    error.value = ''
}
const children: LoadFunction = async (node, resolve, reject) => {
    const { signal } = controller
    try {
        const items = await fetchDepartments(
            node.level ? node.data.id : '',
            signal
        )
        if (signal.aborted) return
        for (const item of items) names.set(item.id, item.path || item.name)
        resolve(items)
    } catch (e) {
        if (!signal.aborted) {
            error.value = failureMessage(e)
            reject()
        }
    }
}
function choose(id: string) {
    const name = names.get(id)
    if (name) emit('change', { id, name })
}
onScopeDispose(() => controller.abort())
</script>
