<template>
    <ont-management-dialog
        title="图投影"
        width="min(94vw,540px)"
        :busy="writing"
        @close="emit('close')">
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error" />
        <el-skeleton
            v-if="!state && loading"
            animated />
        <template v-if="state">
            <el-descriptions :column="1">
                <el-descriptions-item label="状态">
                    <el-tag
                        :type="
                            state.status === 'READY'
                                ? 'success'
                                : state.enabled
                                  ? 'warning'
                                  : 'info'
                        ">
                        {{ labels[state.status] }}
                    </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="待处理">
                    {{ state.pending }}
                </el-descriptions-item>
                <el-descriptions-item label="最近更新">
                    {{
                        state.updatedAt
                            ? date.format(new Date(state.updatedAt))
                            : '—'
                    }}
                </el-descriptions-item>
            </el-descriptions>
            <p>
                Neo4j 保存实例标识和关联路径。对象属性从 PostgreSQL
                读取。图投影不可用时，系统将使用 PostgreSQL 查询。
            </p>
            <el-alert
                v-if="confirm"
                type="warning"
                :closable="false"
                title="将根据已提交的对象和关联重新建立图投影。重建期间，路径查询可能变慢。" />
        </template>
        <template #footer>
            <el-button
                :disabled="writing"
                @click="confirm ? (confirm = false) : emit('close')">
                {{ confirm ? '取消' : '关闭' }}
            </el-button>
            <el-button
                v-if="!confirm"
                :loading="loading"
                @click="load(false)">
                刷新
            </el-button>
            <el-button
                v-if="state?.enabled && canOperate(path, 'rebuild')"
                :disabled="loading || state.status === 'BUILDING'"
                :loading="writing"
                type="primary"
                @click="confirm ? load(true) : (confirm = true)">
                {{ confirm ? '确认重建' : '重建投影' }}
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import {
    ElAlert,
    ElDescriptions,
    ElDescriptionsItem,
    ElTag,
    ElButton,
    ElSkeleton,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { date } from '../types/api'
import { projection, path, type Projection } from './api'
const emit = defineEmits<{ close: [] }>()
const { canOperate } = usePermissions()
const labels: Record<string, string> = {
    DISABLED: '未启用',
    BUILDING: '重建中',
    READY: '已就绪',
    LAGGING: '追赶中',
    FAILED: '失败',
    UNAVAILABLE: '暂不可用',
}
const state = ref<Projection>(),
    loading = ref(false),
    writing = ref(false),
    error = ref(''),
    confirm = ref(false)
let timer: ReturnType<typeof setTimeout> | undefined
const controller = new AbortController()
async function load(rebuild: boolean) {
    if (loading.value || writing.value) return
    clearTimeout(timer)
    error.value = ''
    writing.value = rebuild
    loading.value = !rebuild
    try {
        state.value = await projection(rebuild, controller.signal)
        if (
            !controller.signal.aborted &&
            ['BUILDING', 'LAGGING'].includes(state.value.status)
        )
            timer = setTimeout(() => void load(false), 3500)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        writing.value = false
        loading.value = false
        confirm.value = false
    }
}
onMounted(() => load(false))
onBeforeUnmount(() => {
    clearTimeout(timer)
    controller.abort()
})
</script>
