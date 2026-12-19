<template>
    <aside aria-label="所选资源详情">
        <small>{{ label(vertex.resource.kind) }}</small>
        <h3>{{ vertex.resource.name }}</h3>
        <div class="ont-meta">
            <el-tag
                v-if="
                    vertex.resource.version || vertex.resource.kind === 'MODEL'
                "
                effect="plain">
                V{{ vertex.resource.version }}
            </el-tag>
            <el-tag
                :type="
                    ['FAILED', 'ERROR'].includes(vertex.resource.status)
                        ? 'danger'
                        : 'info'
                ">
                {{ status(vertex.resource.status) }}
            </el-tag>
            <el-button
                text
                bg
                @click="emit('focus', vertex.key)">
                聚焦
            </el-button>
        </div>
        <details>
            <summary>资源标识</summary>
            <span>{{ vertex.resource.id }}</span>
        </details>
        <slot />
        <el-tabs
            v-model="tab"
            stretch>
            <el-tab-pane
                label="直接依赖"
                name="links">
                <section
                    v-for="direction in directions"
                    :key="direction">
                    <h4>
                        {{ direction === 'up' ? '上游' : '下游' }} ·
                        {{ vertex[direction].length }}
                    </h4>
                    <p v-if="!vertex[direction].length">暂无可见依赖</p>
                    <button
                        v-for="edge in vertex[direction]"
                        :key="edge.key"
                        type="button"
                        @click="emit('focus', endpoint(edge, direction))">
                        <span>
                            {{
                                graph.get(endpoint(edge, direction))?.resource
                                    .name
                            }}
                        </span>
                        <small>
                            {{ edge.input.label }} ·
                            {{
                                edge.input.version ||
                                edge.input.kind === 'MODEL'
                                    ? '引用 V' + edge.input.version ||
                                      edge.input.kind === 'MODEL'
                                    : '引用当前版本'
                            }}
                        </small>
                        <small v-if="edge.input.properties?.length">
                            属性 · {{ edge.input.properties.join('、') }}
                        </small>
                        <small
                            v-if="edge.mismatch"
                            class="ont-warning">
                            与展示版本 V{{
                                graph.get(edge.source)?.resource.version
                            }}
                            不一致
                        </small>
                    </button>
                </section>
            </el-tab-pane>
            <el-tab-pane
                label="影响范围"
                name="impact">
                <el-radio-group
                    v-model="mode"
                    size="small">
                    <el-radio-button value="down">下游影响</el-radio-button>
                    <el-radio-button value="up">上游追溯</el-radio-button>
                </el-radio-group>
                <p>
                    可见范围内共 {{ reachable.size }} 个{{
                        mode === 'down' ? '下游' : '上游'
                    }}资源，按最短路径排列。仅分析资源级依赖，排除引用版本与展示版本不一致的路径。
                </p>
                <button
                    v-for="[key, depth] in pageRows"
                    :key="key"
                    type="button"
                    @click="emit('focus', key)">
                    <span>{{ graph.get(key)?.resource.name }}</span>
                    <small>
                        {{ label(graph.get(key)?.resource.kind || '') }} ·
                        {{ depth }} 跳
                    </small>
                </button>
                <el-pagination
                    v-if="reachable.size > 20"
                    v-model:current-page="page"
                    :total="reachable.size"
                    :page-size="20"
                    layout="prev,pager,next"
                    :pager-count="5"
                    size="small" />
            </el-tab-pane>
        </el-tabs>
    </aside>
</template>
<script lang="ts" setup>
import { ref, computed, watch } from 'vue'
import {
    ElTag,
    ElButton,
    ElTabs,
    ElTabPane,
    ElRadioGroup,
    ElRadioButton,
    ElPagination,
} from 'element-plus'
import {
    traverse,
    endpoint,
    label,
    status,
    type Vertex,
    type Index,
    type Direction,
} from './graph'
const props = defineProps<{ graph: Index; vertex: Vertex }>()
const emit = defineEmits<{ focus: [key: string] }>()
const directions = ['up', 'down'] as const
const tab = ref('links'),
    mode = ref<Direction>('down'),
    page = ref(1)
const reachable = computed(() =>
    traverse(props.graph, props.vertex.key, mode.value)
)
watch(reachable, () => {
    page.value = 1
})
const pageRows = computed(() =>
    [...reachable.value].slice((page.value - 1) * 20, page.value * 20)
)
</script>
<style scoped>
aside {
    padding: 16px;
    overflow: auto;
    overflow-wrap: anywhere;
    min-width: 0;
    font-size: 14px;
}
h3 {
    margin: 6px 0 10px;
    font-size: 18px;
}
.ont-meta {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
}
details {
    margin: 12px 0;
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
summary {
    cursor: pointer;
}
h4 {
    margin: 8px 0;
}
small,
p {
    color: var(--el-text-color-secondary);
    font-size: 12px;
    line-height: 1.6;
}
button:not(.el-button) {
    display: grid;
    width: 100%;
    padding: 8px;
    text-align: left;
    gap: 4px;
    border: 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
    background: none;
    color: inherit;
    font-size: 14px;
    cursor: pointer;
    overflow-wrap: anywhere;
}
button:not(.el-button):hover {
    background: var(--el-fill-color-light);
}
.ont-warning {
    color: var(--el-color-warning-dark-2);
}
</style>
