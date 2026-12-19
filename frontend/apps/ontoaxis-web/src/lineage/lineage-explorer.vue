<template>
    <template v-if="vertex.resource.kind === 'OBJECT'">
        <el-button
            v-if="can('object:instance:read') && can('object:type:read')"
            @click="preview = true">
            <ont-icon name="lucide:table" />
            预览对象
        </el-button>
        <object-preview
            v-if="preview"
            :resource="vertex.resource"
            @close="preview = false" />
    </template>
    <section
        v-if="links.length"
        aria-label="关联用途"
        class="ont-lineage-group">
        <strong>关联类型 · {{ links.length }}</strong>
        <template
            v-for="link in links"
            :key="link.node.key">
            <el-popover
                placement="right"
                trigger="hover"
                :width="275"
                :title="link.node.resource.name">
                <template #reference>
                    <button
                        type="button"
                        class="ont-lineage-item"
                        :aria-label="
                            '查看关联用途 · ' + link.node.resource.name
                        "
                        @click="emit('focus', link.node.key)">
                        <ont-icon name="lucide:link-2" />
                        <span>{{ link.node.resource.name }}</span>
                        <small>{{ link.uses.length }} 处</small>
                    </button>
                </template>
                <div
                    v-if="link.uses.length"
                    class="ont-preview-list">
                    <div
                        v-for="use in link.uses"
                        :key="use.edge.key"
                        class="ont-lineage-item">
                        <ont-icon
                            :name="
                                use.edit
                                    ? 'lucide:pencil'
                                    : icon(use.node.resource.kind)
                            " />
                        <span>{{ use.node.resource.name }}</span>
                        <small>
                            {{
                                use.edge.mismatch
                                    ? '版本不一致'
                                    : use.edge.input.label
                            }}
                        </small>
                    </div>
                </div>
                <small v-else>暂无可见使用方</small>
            </el-popover>
        </template>
    </section>
    <section
        v-if="vertex.resource.kind === 'LINK'"
        class="ont-lineage-group"
        aria-label="关联用途">
        <strong>关联用途 · {{ uses.length }}</strong>
        <p v-if="!uses.length">暂无可见使用方</p>
        <button
            v-for="use in uses"
            :key="use.edge.key"
            type="button"
            class="ont-lineage-item"
            @click="emit('focus', use.node.key)">
            <ont-icon
                :name="
                    use.edit ? 'lucide:pencil' : icon(use.node.resource.kind)
                " />
            <span>
                {{ use.node.resource.name }}
                <br />
                <small>
                    {{ label(use.node.resource.kind) }} ·
                    {{ use.edge.input.label }}
                </small>
            </span>
            <el-tag
                v-if="use.edge.mismatch"
                type="warning"
                size="small">
                版本不一致
            </el-tag>
            <el-tag
                v-else-if="use.edit"
                size="small">
                编辑
            </el-tag>
        </button>
        <el-button
            v-if="known.length"
            type="primary"
            link
            @click="emit('add', known)">
            高亮使用方
        </el-button>
    </section>
    <section
        v-if="vertex.resource.kind === 'AUTOMATION'"
        class="ont-lineage-group"
        aria-label="自动化触发分析">
        <strong>触发条件依赖</strong>
        <button
            v-for="edge in conditions"
            :key="edge.key"
            class="ont-lineage-item"
            @click="emit('focus', edge.source)">
            <span>
                {{ graph.get(edge.source)?.resource.name }}
                <br />
                <small>
                    {{ edge.input.label }}
                </small>
            </span>
        </button>
        <p v-if="!conditions.length">暂无可见的条件依赖</p>
        <strong>潜在触发源 · {{ sources.length }}</strong>
        <p>根据订阅事件查找动作，是否触发取决于执行时的对象条件。</p>
        <button
            v-for="source in sources"
            :key="source.action.key"
            type="button"
            class="ont-lineage-item"
            @click="emit('focus', source.action.key)">
            <ont-icon name="lucide:zap" />
            <span>
                {{ source.action.resource.name }}
                <small v-if="source.input.properties?.length">
                    <br />
                    条件属性 · {{ source.input.properties.join('、') }}
                </small>
            </span>
        </button>
        <el-button
            v-if="sources.length"
            type="primary"
            link
            @click="
                emit(
                    'sources',
                    sources.map((s) => s.action.key)
                )
            ">
            在图中显示触发源
        </el-button>
    </section>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElTag, ElPopover } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import { icon, label, type Vertex, type Index } from './graph'
import { triggerSources } from './trigger-sources'
import ObjectPreview from './object-preview.vue'
const { graph, vertex } = defineProps<{ graph: Index; vertex: Vertex }>()
const emit = defineEmits<{
    focus: [key: string]
    sources: [keys: string[]]
    add: [keys: string[]]
}>()
const { can } = usePermissions()
const preview = ref(false)
const conditions = computed(() =>
    vertex.up.filter(
        (e) =>
            !e.mismatch &&
            ['对象触发', '数据集触发', '集合触发'].includes(e.input.label)
    )
)
const sources = computed(() => triggerSources(graph, vertex))
function usages(link: Vertex) {
    return link.down.flatMap((edge) => {
        const node = graph.get(edge.target)
        if (!node) return []
        const edit = !edge.mismatch && edge.input.label === '变更关联'
        return [{ node, edge, edit }]
    })
}
const links = computed(() => {
    if (vertex.resource.kind !== 'OBJECT') return []
    const linked = new Set(
        vertex.down.filter((e) => !e.mismatch).map((e) => e.target)
    )
    return [...linked].flatMap((key) => {
        const node = graph.get(key)
        return node?.resource.kind === 'LINK'
            ? [{ node, uses: usages(node) }]
            : []
    })
})
const uses = computed(() =>
    vertex.resource.kind === 'LINK' ? usages(vertex) : []
)
const known = computed(() => [
    ...new Set(
        uses.value
            .filter((use) => !use.edge.mismatch)
            .map((use) => use.node.key)
    ),
])
</script>
<style scoped>
.ont-lineage-group {
    padding: 12px 0;
    margin-top: 12px;
    border-top: 1px solid var(--el-border-color-light);
}
.ont-lineage-group strong {
    display: block;
    margin: 6px 0;
}
.ont-lineage-item {
    display: flex;
    gap: 8px;
    align-items: center;
    width: 100%;
    padding: 9px 4px;
    box-sizing: border-box;
    background: none;
    border: none;
    color: inherit;
    text-align: left;
    font-size: 13px;
    overflow-wrap: anywhere;
}
.ont-lineage-item span {
    flex: 1;
    min-width: 0;
}
button.ont-lineage-item {
    cursor: pointer;
}
button.ont-lineage-item:hover {
    background: var(--el-fill-color-light);
    color: var(--el-color-primary);
}
.ont-preview-list {
    max-height: 260px;
    overflow: auto;
}
small,
p {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    line-height: 1.55;
}
</style>
