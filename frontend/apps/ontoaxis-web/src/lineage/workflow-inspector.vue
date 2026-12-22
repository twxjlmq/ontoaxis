<template>
    <aside class="ont-inspector">
        <template v-if="pinned.length">
            <header>已固定 · {{ pinned.length }}</header>
            <div
                v-for="item in pinned"
                :key="item.key"
                class="ont-pin">
                <button
                    type="button"
                    @click="emit('select', [item.key])">
                    {{ item.resource.name }}
                </button>
                <el-button
                    text
                    aria-label="取消固定"
                    @click="emit('pin', [item.key], false)">
                    <ont-icon name="lucide:pin-off" />
                </el-button>
            </div>
        </template>
        <header>
            选择详情 · {{ vertices.length }}
            <el-button
                v-if="vertices.length"
                text
                title="固定到左侧"
                aria-label="固定到左侧"
                @click="
                    emit(
                        'pin',
                        vertices.map((v) => v.key),
                        true
                    )
                ">
                <ont-icon name="lucide:pin" />
            </el-button>
        </header>
        <template v-if="vertices.length > 1">
            <div
                v-for="[kind, items] in byKind"
                :key="kind"
                class="ont-pin">
                <button
                    @click="
                        emit(
                            'select',
                            items.map((v) => v.key)
                        )
                    ">
                    {{ label(kind) }} · {{ items.length }}
                </button>
                <el-button
                    text
                    @click="
                        emit(
                            'select',
                            vertices
                                .filter((v) => v.resource.kind !== kind)
                                .map((v) => v.key)
                        )
                    ">
                    排除
                </el-button>
            </div>
            <div
                v-for="v in vertices"
                :key="v.key"
                class="ont-pin">
                <button @click="emit('select', [v.key])">
                    {{ v.resource.name }}
                </button>
                <small>{{ label(v.resource.kind) }}</small>
            </div>
        </template>
        <template v-else-if="active">
            <div
                v-if="active.resource.kind === 'TEXT'"
                class="ont-note">
                <workflow-note :note="active.resource.name" />
                <el-button @click="emit('edit', active)">编辑文本</el-button>
            </div>
            <resource-details
                v-else
                :graph="graph"
                :vertex="active"
                @focus="emit('focus', $event)">
                <a
                    v-if="nativePath(active.resource)"
                    :href="nativePath(active.resource)"
                    target="_blank"
                    rel="noopener"
                    @click.prevent="openNative(active.resource)">
                    在新标签页打开
                    <ont-icon name="lucide:external-link" />
                </a>
                <router-link
                    target="_blank"
                    rel="noopener"
                    :to="{
                        path: '/lineage',
                        query: {
                            kind: active.resource.kind,
                            id: active.resource.id,
                        },
                    }"
                    @click.prevent="openLineage(active.resource)">
                    在数据血缘中打开
                </router-link>
                <lineage-explorer
                    :key="active.key"
                    :graph="graph"
                    :vertex="active"
                    @focus="emit('focus', $event)"
                    @sources="emit('sources', $event)"
                    @add="emit('add', $event)" />
                <usage-panel
                    v-if="
                        ['AGENT', 'AI_LOGIC', 'MODEL'].includes(
                            active.resource.kind
                        )
                    "
                    :resource="active.resource" />
                <template v-if="active.resource.properties?.length">
                    <h4>属性用途</h4>
                    <el-select
                        v-model="property"
                        filterable
                        clearable
                        aria-label="选择对象属性"
                        placeholder="搜索可见属性">
                        <el-option
                            v-for="field in active.resource.properties"
                            :key="field"
                            :value="field"
                            :label="field" />
                    </el-select>
                    <template v-if="property">
                        <p>
                            已知直接引用
                            {{ usages.length }} 处，无法确认的用途未统计。
                        </p>
                        <el-button
                            v-if="usages.length"
                            link
                            type="primary"
                            @click="
                                emit(
                                    'add',
                                    usages.map((e) => e.target)
                                )
                            ">
                            加入并高亮使用方
                        </el-button>
                        <button
                            v-for="edge in usages"
                            :key="edge.key"
                            @click="emit('focus', edge.target)">
                            {{ graph.get(edge.target)?.resource.name }} ·
                            {{ edge.input.label }}
                        </button>
                    </template>
                </template>
            </resource-details>
        </template>
        <el-empty
            v-else
            :image-size="64"
            description="请在图中选择资源" />
    </aside>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElEmpty, ElSelect, ElOption } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import { label, type Index, type Vertex } from './graph'
import { nativePath, type Board } from './workflow'
import ResourceDetails from './resource-details.vue'
import LineageExplorer from './lineage-explorer.vue'
import WorkflowNote from './workflow-note.vue'
import UsagePanel from './usage-panel.vue'
import type { Resource } from './api'
const props = defineProps<{ graph: Index; board: Board; vertices: Vertex[] }>()
const router = useRouter()
const emit = defineEmits<{
    select: [keys: string[]]
    focus: [key: string]
    pin: [keys: string[], pin: boolean]
    add: [keys: string[]]
    sources: [keys: string[]]
    edit: [vertex: Vertex]
}>()
const active = computed(() => props.vertices[0])
function openNative(resource: Resource) {
    const href = nativePath(resource)
    if (href) openInternalRouteInNewTab(href)
}
function openLineage(resource: Resource) {
    openInternalRouteInNewTab(
        router.resolve({
            path: '/lineage',
            query: { kind: resource.kind, id: resource.id },
        }).href
    )
}
const pinned = computed(() =>
    props.board.entries
        .filter((e) => e.pin)
        .flatMap((e) => props.graph.get(e.key) ?? [])
)
const byKind = computed(() => {
    const m = new Map<string, Vertex[]>()
    for (const v of props.vertices) {
        const k = v.resource.kind
        if (!m.has(k)) m.set(k, [])
        m.get(k)?.push(v)
    }
    return m
})
const property = ref('')
watch(active, () => {
    property.value = ''
})
const usages = computed(
    () =>
        active.value?.down.filter(
            (e) => !e.mismatch && e.input.properties?.includes(property.value)
        ) ?? []
)
</script>
<style scoped>
.ont-inspector {
    font-size: 14px;
    overflow-wrap: anywhere;
}
header,
.ont-pin {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: space-between;
    padding: 6px 14px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
header {
    background: var(--el-fill-color-lighter);
    font-weight: 600;
    min-height: 34px;
}
.ont-note {
    padding: 14px;
    white-space: pre-wrap;
}
small,
p {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
.ont-inspector button:not(.el-button) {
    font-size: 14px;
    cursor: pointer;
    border: none;
    background: none;
    flex: 1;
    text-align: left;
    color: var(--el-text-color-primary);
    padding: 6px 0;
    overflow-wrap: anywhere;
}
.ont-inspector button:not(.el-button):hover,
a {
    color: var(--el-color-primary);
}
a {
    display: block;
    text-decoration: none;
    margin: 10px 0;
    font-size: 13px;
}
h4 {
    margin: 14px 0 6px;
}
</style>
