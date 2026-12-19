<template>
    <div
        class="ont-search"
        aria-label="资源搜索"
        role="search">
        <el-input
            v-model="word"
            clearable
            placeholder="名称、标识或对象属性"
            :maxlength="160"
            aria-label="搜索资源"
            @keyup.enter="add(results.slice(0, 1))" />
        <el-select
            v-model="kind"
            clearable
            value-on-clear=""
            placeholder="全部资源类型"
            aria-label="资源类型">
            <el-option
                v-for="type in kinds"
                :key="type"
                :value="type"
                :label="label(type)" />
        </el-select>
        <div class="ont-count">
            匹配 {{ results.length }} 个资源
            <el-button
                link
                type="primary"
                :disabled="!results.length"
                @click="add(results)">
                全部添加
            </el-button>
        </div>
        <div
            v-for="v in pageRows"
            :key="v.key"
            class="ont-row">
            <button
                type="button"
                :aria-label="'聚焦 ' + v.resource.name"
                @click="emit('focus', v.key)">
                <ont-icon :name="icon(v.resource.kind)" />
                <span>
                    {{ v.resource.name }}
                    <small>
                        {{ label(v.resource.kind) }} ·
                        {{ status(v.resource.status) }}
                    </small>
                </span>
            </button>
            <el-button
                text
                :aria-label="'添加 ' + v.resource.name"
                :title="visible.has(v.key) ? '定位并选中' : '添加到画布'"
                @click="add([v])">
                <ont-icon
                    :name="
                        visible.has(v.key)
                            ? 'lucide:locate-fixed'
                            : 'lucide:plus'
                    " />
            </el-button>
        </div>
        <el-empty
            v-if="!results.length"
            :image-size="60"
            description="未匹配到资源" />
        <el-pagination
            v-if="results.length > 30"
            v-model:current-page="page"
            :total="results.length"
            :page-size="30"
            :pager-count="5"
            size="small"
            layout="prev,pager,next" />
    </div>
</template>
<script setup lang="ts">
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import {
    ElInput,
    ElButton,
    ElSelect,
    ElOption,
    ElEmpty,
    ElPagination,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { label, icon, status, type Index, type Vertex } from './graph'
const props = defineProps<{ graph: Index; visible: Set<string> }>()
const emit = defineEmits<{
    add: [ids: string[]]
    focus: [key: string]
    match: [keys: string[]]
}>()
const word = ref(''),
    kind = ref(''),
    page = ref(1)
const rows = computed(() => [...props.graph.values()])
const kinds = computed(() => [
    ...new Set(rows.value.map((v) => v.resource.kind)),
])
const results = computed(() =>
    rows.value.filter(
        ({ resource: r }) =>
            (!kind.value || r.kind === kind.value) &&
            [r.name, r.id, ...(r.properties ?? [])].some((s) =>
                s.toLowerCase().includes(word.value.trim().toLowerCase())
            )
    )
)
const pageRows = computed(() =>
    results.value.slice((page.value - 1) * 30, page.value * 30)
)
function add(list: Vertex[]) {
    if (list.length)
        emit(
            'add',
            list.map((v) => v.key)
        )
}
watch(results, (rows) => {
    page.value = 1
    emit('match', kind.value || word.value.trim() ? rows.map((v) => v.key) : [])
})
onBeforeUnmount(() => emit('match', []))
</script>
<style scoped>
.ont-search {
    display: grid;
    gap: 10px;
    padding: 14px;
    grid-template-columns: minmax(0, 1fr);
}
.ont-count,
.ont-row,
.ont-row button {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-count,
.ont-row {
    justify-content: space-between;
}
.ont-count,
small {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
small {
    display: block;
    margin-top: 4px;
}
.ont-row button:first-child {
    flex: 1;
    padding: 6px 0;
    background: none;
    color: inherit;
    border: none;
    text-align: left;
    font-size: 14px;
    overflow-wrap: anywhere;
    cursor: pointer;
}
.ont-row button:first-child:hover {
    color: var(--el-color-primary);
}
</style>
