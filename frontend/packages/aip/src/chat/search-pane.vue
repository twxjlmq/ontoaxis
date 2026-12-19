<template>
    <section class="ont-search-panel">
        <form @submit.prevent="search">
            <el-input
                v-model="query"
                clearable
                :placeholder="'搜索' + name"
                :aria-label="'搜索' + name"
                :maxlength="128"
                @clear="search" />
            <el-button
                native-type="submit"
                :aria-label="'查找' + name"
                :loading="loading">
                <ont-icon name="lucide:search" />
            </el-button>
        </form>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="refresh">
                重试
            </el-button>
        </el-alert>
        <div
            v-else
            class="ont-options">
            <p v-if="loading">正在查询…</p>
            <p v-else-if="!rows.length">暂无匹配的{{ name }}</p>
            <slot
                v-for="row in rows"
                :key="row.id"
                :row="row" />
        </div>
        <el-pagination
            v-if="total > (size ?? 20)"
            v-model:current-page="page"
            :page-size="size ?? 20"
            layout="prev, pager, next"
            :pager-count="5"
            :total="total"
            size="small" />
    </section>
</template>
<script lang="ts" setup generic="T extends { id: string }">
import { ref, shallowRef, onScopeDispose, watch } from 'vue'
import { ElInput, ElButton, ElPagination, ElAlert } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
const props = defineProps<{
    name: string
    size?: number
    read: (
        query: string,
        page: number,
        signal: AbortSignal
    ) => Promise<{ items: T[]; total: number }>
}>()
const query = ref(''),
    page = ref(1),
    total = ref(0),
    rows = shallowRef<T[]>([])
const loading = ref(false),
    error = ref('')
let active: AbortController | undefined
let applied = ''
function search() {
    applied = query.value.trim()
    if (page.value === 1) void refresh()
    else page.value = 1
}
async function refresh() {
    active?.abort()
    const controller = (active = new AbortController())
    loading.value = true
    error.value = ''
    rows.value = []
    try {
        const next = await props.read(applied, page.value, controller.signal)
        if (controller.signal.aborted) return
        total.value = next.total
        if (!next.items.length && page.value > 1) {
            page.value = 1
            return
        }
        rows.value = next.items
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
watch(page, refresh, { immediate: true })
onScopeDispose(() => active?.abort())
defineExpose({ refresh })
</script>
<style scoped>
.ont-search-panel {
    display: flex;
    min-height: 0;
    flex-direction: column;
    gap: 12px;
}
form {
    display: flex;
    gap: 4px;
}
.ont-options {
    display: flex;
    flex-direction: column;
    gap: 6px;
    overflow: auto;
}
p {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-base);
}
.el-pagination {
    justify-content: center;
}
</style>
