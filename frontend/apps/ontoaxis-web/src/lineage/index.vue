<template>
    <section class="ont-lineage">
        <header>
            <ont-icon name="lucide:workflow" />
            <h2>数据血缘</h2>
            <small>仅显示当前权限内的资源与依赖</small>
            <div class="ont-toolbar">
                <router-link
                    id="ont-open-workflow"
                    title="在工作流血缘中打开 (Ctrl / ⌘ + I)"
                    :to="{
                        path: '/workflow-lineage',
                        query: vertex
                            ? {
                                  kind: vertex.resource.kind,
                                  id: vertex.resource.id,
                              }
                            : {},
                    }"
                    target="_blank"
                    rel="noopener"
                    @click.prevent="openWorkflow">
                    工作流血缘
                </router-link>
                <el-segmented
                    v-model="colorMode"
                    :options="['资源类型', '评估通过率']"
                    aria-label="节点着色" />

                <el-button
                    :disabled="!expandable('up')"
                    @click="expand('up')">
                    <template #icon>
                        <ont-icon name="lucide:arrow-left" />
                    </template>
                    展开上游
                </el-button>
                <el-button
                    :disabled="!expandable('down')"
                    @click="expand('down')">
                    展开下游
                    <ont-icon name="lucide:arrow-right" />
                </el-button>
                <el-button
                    :disabled="!vertex"
                    @click="focus(selected)">
                    聚焦所选
                </el-button>
                <el-button
                    :loading="loading"
                    @click="load">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    刷新
                </el-button>
            </div>
        </header>
        <el-alert
            v-if="error"
            :closable="false"
            type="error"
            :title="error" />
        <el-alert
            v-else-if="truncated"
            :closable="false"
            type="warning"
            title="返回的血缘图已截断，影响范围与路径可能不完整。" />
        <el-alert
            v-if="
                !loading &&
                !error &&
                route.query.id &&
                route.query.kind &&
                !graph.has(target)
            "
            type="info"
            title="指定资源未出现在本次可见结果中。可在资源列表选择其他节点。" />
        <el-alert
            v-if="limited"
            :closable="false"
            type="info"
            title="画布未展示全部节点，请从资源列表或依赖详情聚焦目标资源。" />
        <el-skeleton
            v-if="loading"
            animated />
        <div
            v-else-if="vertex"
            class="ont-browser">
            <aside aria-label="资源搜索">
                <h3>资源 · {{ results.length }}</h3>
                <el-input
                    v-model="keyword"
                    clearable
                    aria-label="搜索资源"
                    placeholder="资源名称或标识"
                    :maxlength="160"
                    @keyup.enter="locate" />
                <el-select
                    v-model="kind"
                    clearable
                    placeholder="全部资源类型"
                    aria-label="资源类型"
                    value-on-clear="">
                    <el-option
                        v-for="item in available"
                        :key="item"
                        :value="item"
                        :label="label(item)" />
                </el-select>
                <nav>
                    <p v-if="!results.length">未匹配到资源</p>
                    <button
                        v-for="item in pageRows"
                        :key="item.key"
                        :aria-pressed="item.key === selected"
                        type="button"
                        @click="focus(item.key)">
                        <ont-icon :name="icon(item.resource.kind)" />
                        <span>
                            {{ item.resource.name }}
                            <small>
                                {{ label(item.resource.kind)
                                }}{{
                                    item.resource.version
                                        ? ' · V' + item.resource.version
                                        : ''
                                }}
                            </small>
                        </span>
                    </button>
                </nav>
                <el-pagination
                    v-if="results.length > 30"
                    v-model:current-page="page"
                    size="small"
                    :page-size="30"
                    :total="results.length"
                    layout="prev,pager,next"
                    :pager-count="5" />
            </aside>
            <main>
                <lineage-canvas
                    :graph="graph"
                    :root="root"
                    :selected="selected"
                    :visible="visible"
                    :matches="matches"
                    :filtered="filtered"
                    :color-by-evals="colorMode === '评估通过率'"
                    @select="selected = $event" />
                <footer>
                    <eval-panel
                        :vertex="vertex"
                        :color-by-evals="colorMode === '评估通过率'"
                        @focus="focus" />
                    <div v-if="colorMode === '资源类型'">
                        画布 {{ visible.size }} / {{ graph.size }} ·
                        箭头由上游指向下游 · 橙色虚线表示引用版本与展示版本不同
                    </div>
                </footer>
            </main>
            <resource-details
                :graph="graph"
                :vertex="vertex"
                @focus="focus" />
        </div>
        <el-empty
            v-else-if="!error"
            description="暂无可见资源" />
    </section>
</template>
<script setup lang="ts">
import {
    ref,
    computed,
    onScopeDispose,
    shallowRef,
    watch,
    onMounted,
} from 'vue'
import { useEventListener } from '@vueuse/core'
import { useRoute, useRouter } from 'vue-router'
import {
    ElButton,
    ElSegmented,
    ElInput,
    ElSelect,
    ElOption,
    ElEmpty,
    ElAlert,
    ElSkeleton,
    ElPagination,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage, openInternalRouteInNewTab } from '@ontoaxis/web'
import { fetchGraph } from './api'
import {
    indexGraph,
    label,
    icon,
    keyOf,
    endpoint,
    type Direction,
    type Index,
} from './graph'
import LineageCanvas from './lineage-canvas.vue'
import ResourceDetails from './resource-details.vue'
import EvalPanel from './eval-panel.vue'
const colorMode = ref('资源类型')
const route = useRoute()
const router = useRouter()
const graph = shallowRef<Index>(new Map())
const selected = ref(''),
    root = ref(''),
    visible = shallowRef(new Set<string>())
const loading = ref(false),
    error = ref(''),
    truncated = ref(false),
    limited = ref(false)
const keyword = ref(''),
    kind = ref(''),
    page = ref(1)
const available = computed(() => [
    ...new Set([...graph.value.values()].map((item) => item.resource.kind)),
])
const vertex = computed(() => graph.value.get(selected.value))
const filtered = computed(() => !!keyword.value.trim() || !!kind.value)
const results = computed(() => {
    const search = keyword.value.trim().toLowerCase()
    return [...graph.value.values()].filter(
        ({ resource }) =>
            (!kind.value || resource.kind === kind.value) &&
            [resource.name, resource.id].some((text) =>
                text.toLowerCase().includes(search)
            )
    )
})
watch(results, () => {
    page.value = 1
})
const pageRows = computed(() =>
    results.value.slice((page.value - 1) * 30, page.value * 30)
)
const matches = computed(
    () => new Set(filtered.value ? results.value.map((item) => item.key) : [])
)
function openWorkflow() {
    const { href } = router.resolve({
        path: '/workflow-lineage',
        query: vertex.value
            ? { kind: vertex.value.resource.kind, id: vertex.value.resource.id }
            : {},
    })
    openInternalRouteInNewTab(href)
}
function locate() {
    if (results.value[0]) focus(results.value[0].key)
}
// 画布限制只控制渲染量。搜索和影响范围使用完整的授权图。
const canvasLimit = 150
function expandable(direction: Direction) {
    return vertex.value?.[direction].some(
        (edge) => !visible.value.has(endpoint(edge, direction))
    )
}
function expand(direction: Direction) {
    if (!vertex.value) return
    const scope = new Set(visible.value)
    for (const edge of vertex.value[direction]) {
        const key = endpoint(edge, direction)
        if (scope.has(key)) continue
        if (scope.size >= canvasLimit) {
            limited.value = true
            break
        }
        scope.add(key)
    }
    visible.value = scope
}
function focus(key: string) {
    if (!graph.value.has(key)) return
    limited.value = false
    selected.value = root.value = key
    visible.value = new Set([key])
    expand('up')
    expand('down')
}
const target = computed(() =>
    keyOf({
        kind: String(route.query.kind || ''),
        id: String(route.query.id || ''),
    })
)
watch(target, focus)
let active: AbortController | undefined
async function load() {
    active?.abort()
    const request = (active = new AbortController())
    loading.value = true
    error.value = ''
    truncated.value = limited.value = false
    graph.value = new Map()
    try {
        const data = await fetchGraph(request.signal)
        if (request.signal.aborted) return
        graph.value = indexGraph(data.nodes)
        truncated.value = data.truncated
        if (!available.value.includes(kind.value)) kind.value = ''
        const fallback =
            data.nodes.find((item) => item.kind === 'OBJECT') || data.nodes[0]
        if (fallback) {
            const existing = [selected.value, target.value].find((key) =>
                graph.value.has(key)
            )
            focus(existing || keyOf(fallback))
        }
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!request.signal.aborted) loading.value = false
    }
}
useEventListener(window, 'keydown', (event) => {
    if (
        event.defaultPrevented ||
        event.isComposing ||
        event.repeat ||
        !(event.ctrlKey || event.metaKey) ||
        event.key.toLowerCase() !== 'i' ||
        (event.target instanceof Element &&
            event.target.closest(
                'input,textarea,select,[contenteditable=true],[role=combobox],[role=dialog]'
            ))
    )
        return
    event.preventDefault()
    document.getElementById('ont-open-workflow')?.click()
})
onMounted(load)
onScopeDispose(() => active?.abort())
</script>
<style scoped>
.ont-lineage {
    display: flex;
    flex-direction: column;
    gap: 12px;
    min-width: 0;
    height: calc(100dvh - 126px);
    min-height: 520px;
}
header,
.ont-toolbar {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
}
header > .el-icon {
    font-size: 22px;
    color: var(--el-color-primary);
}
h2,
h3 {
    font-size: 18px;
    margin: 0;
}
h3 {
    font-size: 14px;
}
.ont-toolbar {
    margin-left: auto;
}
.el-button {
    margin: 0;
}
.ont-browser {
    display: grid;
    flex: 1;
    grid-template-columns: clamp(200px, 18vw, 280px) minmax(0, 1fr) clamp(
            248px,
            22vw,
            340px
        );
    min-height: 0;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    overflow: hidden;
}
aside[aria-label='资源搜索'] {
    display: flex;
    min-height: 0;
    flex-direction: column;
    gap: 12px;
    padding: 14px;
    overflow: auto;
}
nav {
    overflow: auto;
    flex: 1;
    min-height: 96px;
}
nav button {
    display: flex;
    gap: 10px;
    align-items: center;
    padding: 10px;
    border: 0;
    border-radius: var(--el-border-radius-base);
    text-align: left;
    width: 100%;
    background: none;
    color: inherit;
    cursor: pointer;
    overflow-wrap: anywhere;
    font-size: 14px;
}
nav button:hover {
    background: var(--el-fill-color-light);
}
nav button[aria-pressed='true'] {
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
nav small {
    display: block;
    margin-top: 4px;
}
small,
footer {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
main {
    display: grid;
    min-width: 0;
    min-height: 0;
    grid-template-rows: minmax(0, 1fr) auto;
    border-inline: 1px solid var(--el-border-color);
    overflow: hidden;
}
footer {
    min-width: 0;
    overflow: auto;
    max-height: 200px;
    padding: 8px 12px;
    border-top: 1px solid var(--el-border-color);
}
@media (max-width: 1080px) {
    .ont-lineage {
        height: auto;
    }
    .ont-browser {
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: 260px 470px auto;
    }
    main {
        border: 1px solid var(--el-border-color);
    }
}
</style>
