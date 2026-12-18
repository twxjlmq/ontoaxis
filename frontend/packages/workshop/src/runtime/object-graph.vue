<template>
    <el-skeleton
        v-if="loading"
        :rows="3"
        animated />
    <el-alert
        v-else-if="error"
        type="error"
        :title="error"
        :closable="false">
        <el-button
            link
            @click="retry++">
            重试
        </el-button>
    </el-alert>
    <div
        v-else-if="paths.length"
        class="ont-object-graph">
        <component
            :is="api.RelationshipGraph"
            :paths="paths"
            @open="inspect" />
        <div class="ont-graph-page">
            <span>当前对象的直接关联 · 共 {{ total }} 条</span>
            <el-pagination
                v-if="total > 20"
                size="small"
                layout="prev,pager,next"
                :current-page="page"
                :page-size="20"
                :total="total"
                :pager-count="5"
                @current-change="page = $event" />
        </div>
    </div>
    <p v-else>暂无关联对象</p>
    <ont-management-dialog
        v-if="opened"
        title="关联对象"
        @close="opened = undefined">
        <el-skeleton
            v-if="reading"
            animated
            :rows="3" />
        <el-alert
            v-else-if="detailError"
            type="error"
            :title="detailError"
            :closable="false">
            <el-button
                link
                @click="inspect(opened.id, opened.typeId)">
                重试
            </el-button>
        </el-alert>
        <ont-object-properties
            v-else-if="detail"
            :fields="detail.definition.properties"
            :row="detail.instance" />
        <template #footer>
            <el-button @click="opened = undefined">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref, shallowRef, watch } from 'vue'
import { ElSkeleton, ElAlert, ElButton, ElPagination } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { OntObjectProperties } from '@ontoaxis/renderer'
import { failureMessage } from '@ontoaxis/web'
import { useWidgetContext } from './use-workshop-state'
const { objectId } = defineProps<{ objectId: string }>()
const { api } = useWidgetContext()
const page = ref(1),
    total = ref(0),
    retry = ref(0),
    loading = ref(false),
    error = ref('')
const links = shallowRef<
    Awaited<ReturnType<typeof api.fetchInstances>>['items']
>([])
watch(
    [() => objectId, page, retry],
    async ([id, p], _, cleanup) => {
        const controller = new AbortController()
        cleanup(() => controller.abort())
        loading.value = true
        error.value = ''
        links.value = []
        try {
            const result = await api.fetchInstances(
                { objectId: id },
                false,
                p,
                controller.signal
            )
            if (controller.signal.aborted) return
            links.value = result.items
            total.value = result.total
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
const paths = computed(() =>
    links.value.map((edge) => {
        const from = {
            id: edge.sourceId,
            typeId: edge.sourceTypeId,
            title: edge.sourceTitle,
        }
        const to = {
            id: edge.targetId,
            typeId: edge.targetTypeId,
            title: edge.targetTitle,
        }
        const reverse = edge.sourceId !== objectId
        return {
            nodes: reverse ? [to, from] : [from, to],
            labels: [reverse ? edge.reverseName : edge.forwardName],
            edgeIds: [edge.id],
        }
    })
)
const opened = ref<{ id: string; typeId: string }>()
const detail = shallowRef<Awaited<ReturnType<typeof api.fetchObject>>>()
const reading = ref(false),
    detailError = ref('')
function inspect(id: string, typeId: string) {
    opened.value = { id, typeId }
}
watch(opened, async (item, _, cleanup) => {
    detail.value = undefined
    if (!item) return
    const ctrl = new AbortController()
    cleanup(() => ctrl.abort())
    reading.value = true
    detailError.value = ''
    try {
        const result = await api.fetchObject(item.typeId, item.id, ctrl.signal)
        if (!ctrl.signal.aborted) detail.value = result
    } catch (e) {
        if (!ctrl.signal.aborted) detailError.value = failureMessage(e)
    } finally {
        if (!ctrl.signal.aborted) reading.value = false
    }
})
</script>
<style scoped>
.ont-graph-page {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    flex-wrap: wrap;
    margin-top: 8px;
    color: var(--el-text-color-secondary);
}
</style>
