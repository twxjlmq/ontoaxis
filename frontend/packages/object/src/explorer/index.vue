<template>
    <div class="ont-explorer">
        <aside>
            <h2>
                <ont-icon name="lucide:boxes" />
                对象类型
            </h2>
            <el-input
                v-model="keyword"
                aria-label="搜索对象类型"
                placeholder="搜索对象类型"
                clearable
                maxlength="100">
                <template #prefix><ont-icon name="lucide:search" /></template>
            </el-input>
            <div
                v-if="error"
                role="alert">
                {{ error }}
                <el-button
                    link
                    type="primary"
                    @click="load(page)">
                    重试
                </el-button>
            </div>
            <div
                v-else-if="loading"
                role="status">
                正在加载类型…
            </div>
            <nav
                v-else-if="types.length"
                aria-label="对象类型列表">
                <button
                    v-for="item in types"
                    :key="item.id"
                    type="button"
                    :title="item.name + ' · ' + item.code"
                    :aria-pressed="selected?.id === item.id"
                    @click="selected = item">
                    <ont-icon
                        :name="item.icon || 'lucide:box'"
                        :style="{ color: item.color }" />
                    <sync-icon :active="item.syncing" />
                    <span>{{ item.name }}</span>
                </button>
            </nav>
            <span v-else>没有符合条件的对象类型</span>
            <el-pagination
                v-if="total > 50"
                size="small"
                layout="prev, slot, next"
                :current-page="page"
                :page-size="50"
                :total="total"
                @current-change="load">
                {{ page }} / {{ Math.ceil(total / 50) }}
            </el-pagination>
        </aside>
        <section>
            <exploration-workspace
                v-if="selected"
                :key="selected.id"
                :type="selected" />
            <el-empty
                v-else
                :description="
                    loading ? '加载中…' : '选择一个对象类型开始浏览'
                " />
        </section>
    </div>
</template>
<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElInput, ElPagination, ElButton, ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import type { Summary } from '../types/api'
import { fetchTypes } from './api'
import SyncIcon from '../sync/sync-icon.vue'
import ExplorationWorkspace from './exploration-workspace.vue'
defineOptions({ name: 'ObjectExplorerPage' })
const selected = ref<Summary>(),
    types = ref<Summary[]>([])
const loading = ref(false),
    keyword = ref(''),
    page = ref(1),
    total = ref(0),
    error = ref('')
let current: AbortController | undefined
async function load(target: number) {
    current?.abort()
    const controller = (current = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const result = await fetchTypes(
            keyword.value.trim(),
            target,
            controller.signal
        )
        if (controller.signal.aborted) return
        types.value = result.items
        selected.value ??= result.items[0]
        page.value = target
        total.value = result.total
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (controller === current) loading.value = false
    }
}
watch(keyword, (_, __, cleanup) => {
    current?.abort()
    const timer = setTimeout(() => void load(1), 250)
    cleanup(() => clearTimeout(timer))
})
onMounted(() => load(1))
onBeforeUnmount(() => current?.abort())
</script>
<style scoped>
.ont-explorer {
    display: grid;
    grid-template-columns: clamp(200px, 17vw, 264px) minmax(0, 1fr);
    border: 1px solid var(--el-border-color-light);
    border-radius: 12px;
    background: var(--el-bg-color);
    min-height: min(680px, 75vh);
}
aside {
    padding: 18px 14px;
    display: flex;
    flex-direction: column;
    gap: 14px;
    min-width: 0;
    border-right: 1px solid var(--el-border-color-light);
}
section {
    min-width: 0;
    padding: 20px;
}
h2,
button {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 0;
}
h2 {
    font-size: 16px;
}
nav {
    display: grid;
    gap: 3px;
    max-height: max(240px, calc(100dvh - 320px));
    overflow: auto;
}
button {
    background: transparent;
    border: 0;
    border-radius: 6px;
    cursor: pointer;
    color: var(--el-text-color-regular);
    font: inherit;
    padding: 10px;
    min-width: 0;
}
button span {
    text-overflow: ellipsis;
    white-space: nowrap;
    overflow: hidden;
}
button:hover {
    background: var(--el-fill-color-light);
}
button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
    font-weight: 600;
}
@media (max-width: 930px) {
    .ont-explorer {
        grid-template-columns: minmax(0, 1fr);
        align-content: start;
    }
    aside {
        border-right: none;
        border-bottom: 1px solid var(--el-border-color-light);
        padding: 12px;
        gap: 8px;
    }
    nav {
        display: flex;
        overflow: auto;
    }
    button {
        flex: none;
        max-width: 210px;
    }
    section {
        padding: 14px;
    }
}
</style>
