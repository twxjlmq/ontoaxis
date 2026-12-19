<template>
    <aside class="ont-app-panel">
        <header>
            Workshop
            <el-button
                text
                aria-label="关闭 Workshop"
                @click="emit('open', '')">
                <ont-icon name="lucide:x" />
            </el-button>
        </header>
        <el-select
            :model-value="item.key"
            aria-label="选择应用"
            @update:model-value="emit('open', $event)">
            <el-option
                v-for="app in apps"
                :key="app.key"
                :label="app.resource.name"
                :value="app.key" />
        </el-select>
        <h4>组件与变量</h4>
        <small>选择组件或变量，在图上定位其依赖资源。</small>
        <p v-if="!groups.size">暂无可见组件或变量依赖</p>
        <button
            v-for="[name, keys] in groups"
            :key="name"
            :aria-pressed="keys.some((k) => selection.includes(k))"
            @click="emit('highlight', keys)">
            {{ name }} · {{ keys.length }}
        </button>
        <h4>引用的资源</h4>
        <button
            v-for="k in entities"
            :key="k"
            :aria-pressed="selection.includes(k)"
            @click="emit('highlight', [k])">
            <ont-icon :name="icon(graph.get(k)?.resource.kind || '')" />
            {{ graph.get(k)?.resource.name }}
        </button>
    </aside>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElSelect, ElOption } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { icon, type Vertex, type Index } from './graph'
const props = defineProps<{
    graph: Index
    item: Vertex
    apps: Vertex[]
    selection: string[]
}>()
const emit = defineEmits<{ highlight: [keys: string[]]; open: [key: string] }>()
const entities = computed(() => [
    ...new Set(props.item.up.map((e) => e.source)),
])
const groups = computed(() => {
    const m = new Map<string, string[]>()
    for (const e of props.item.up) {
        const key = e.input.label
        if (!/^(组件|变量) · /.test(key)) continue
        const list = m.get(key) ?? []
        if (!list.includes(e.source)) list.push(e.source)
        m.set(key, list)
    }
    return m
})
</script>
<style scoped>
.ont-app-panel {
    padding: 12px;
    overflow: auto;
    background: var(--el-bg-color);
    border-left: 1px solid var(--el-border-color);
}
header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 10px;
    font-weight: 600;
}
small,
p {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
h4 {
    margin: 16px 0 8px;
}
button:not(.el-button) {
    display: block;
    width: 100%;
    padding: 10px;
    text-align: left;
    border-radius: 4px;
    cursor: pointer;
    color: inherit;
    background: none;
    border: 0;
    overflow-wrap: anywhere;
}
button:not(.el-button):hover,
button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
</style>
