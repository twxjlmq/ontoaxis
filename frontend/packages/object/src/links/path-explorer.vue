<template>
    <section>
        <div class="ont-steps">
            <path-step
                v-for="(start, index) in starts"
                :key="start.key"
                :type-id="start.type"
                :number="index + 1"
                :name="start.name"
                @choose="(row, reverse) => choose(index, row, reverse)" />
            <el-button
                type="primary"
                :loading="loading"
                :disabled="steps.length !== 3"
                @click="load(1)">
                查询路径
            </el-button>
        </div>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <template v-else-if="result">
            <p>
                {{ result.total }} 个关联终点 ·
                {{
                    result.plan === 'NEO4J'
                        ? 'Neo4j + PostgreSQL'
                        : 'PostgreSQL'
                }}
                · 每个终点展示一条路径
            </p>
            <relationship-graph
                v-if="paths.length"
                :paths="paths"
                @open="(id, type) => emit('open', id, type)" />
            <ont-data-table
                size="small"
                :data="paths"
                row-key="key"
                empty-text="没有匹配的路径">
                <column
                    v-for="(step, index) in steps"
                    :key="index + '-' + step.id"
                    :label="step.name"
                    min-width="160">
                    <template #default="{ row }">
                        <el-button
                            v-if="row.nodes[index + 1]"
                            link
                            type="primary"
                            @click="visit(row, index + 1)">
                            {{ row.nodes[index + 1]?.title }}
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
            <el-pagination
                layout="total, prev, slot, next"
                :total="result.total"
                :page-size="10"
                :current-page="page"
                @current-change="load">
                {{ page }}
            </el-pagination>
        </template>
    </section>
</template>
<script setup lang="ts">
import { ref, computed, onBeforeUnmount } from 'vue'
import { ElButton, ElAlert, ElPagination, ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchPaths, type PathResult, type LinkType } from './api'
import PathStep from './path-step.vue'
import RelationshipGraph from './relationship-graph.vue'
const { startId, typeId } = defineProps<{ startId: string; typeId: string }>()
const emit = defineEmits<{ open: [id: string, typeId: string] }>()
type Route = PathResult['paths'][number]
const Column = ElTableColumn<Route>
const steps = ref<
    {
        id: string
        reverse: boolean
        type: string
        name: string
        label: string
    }[]
>([])
const starts = computed(() => [
    { type: typeId, name: '起点对象', key: 'origin' },
    ...steps.value.slice(0, 2).map((s, i) => ({
        type: s.type,
        name: s.name,
        key: i + '-' + s.id + '-' + s.reverse,
    })),
])
const result = ref<PathResult>(),
    page = ref(1),
    loading = ref(false),
    error = ref('')
const paths = computed(
    () =>
        result.value?.paths.map((p) => ({
            ...p,
            key: p.edgeIds.join('/'),
            labels: steps.value.map((s) => s.label),
        })) ?? []
)
function visit(row: Route, index: number) {
    const node = row.nodes[index]
    if (node) emit('open', node.id, node.typeId)
}
let current: AbortController | undefined
function choose(index: number, row: LinkType, reverse: boolean) {
    current?.abort()
    loading.value = false
    result.value = undefined
    error.value = ''
    const d = row.definition
    steps.value.splice(index, 3, {
        id: row.id,
        reverse,
        type: reverse ? d.sourceTypeId : d.targetTypeId,
        name: reverse ? row.sourceTypeName : row.targetTypeName,
        label: reverse ? d.reverseName : d.forwardName,
    })
}
async function load(target: number) {
    if (steps.value.length !== 3) return
    current?.abort()
    const controller = (current = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const next = await fetchPaths(
            {
                startId,
                linkTypeIds: steps.value.map((s) => s.id),
                reverse: steps.value.map((s) => s.reverse),
                page: target,
                pageSize: 10,
            },
            controller.signal
        )
        if (!controller.signal.aborted) {
            page.value = target
            result.value = next
        }
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (current === controller) loading.value = false
    }
}
onBeforeUnmount(() => current?.abort())
</script>
<style scoped>
.ont-steps {
    display: flex;
    align-items: end;
    gap: 14px;
    margin: 16px 0;
    flex-wrap: wrap;
}
.ont-steps > div {
    flex: 1 1 164px;
}
p {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.el-pagination {
    margin-top: 12px;
    justify-content: flex-end;
}
</style>
