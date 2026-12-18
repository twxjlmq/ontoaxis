<template>
    <el-select
        :model-value="selected || undefined"
        filterable
        remote
        :remote-method="search"
        :loading="loading"
        :aria-label="label"
        :placeholder="'搜索' + label"
        @visible-change="open"
        @change="choose">
        <el-option
            v-if="selected && !data?.items.some((item) => item.id === selected)"
            :value="selected"
            :label="name || '正在读取已选项…'"
            hidden />
        <el-option
            v-for="o in data?.items"
            :key="o.id"
            :value="o.id"
            :label="o.label"
            :disabled="o.disabled" />
        <template #label>{{ name || '正在读取已选项…' }}</template>
        <template #empty>
            <div class="ont-empty">{{ error || '暂无可选项' }}</div>
        </template>
        <template #footer>
            <el-pagination
                v-if="data && data.total > 20"
                v-model:current-page="page"
                size="small"
                layout="prev,pager,next"
                :pager-count="5"
                :page-size="20"
                :total="data.total" />
            <el-button
                v-if="error"
                link
                @click="refresh">
                重新加载
            </el-button>
        </template>
    </el-select>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton, ElSelect, ElOption, ElPagination } from 'element-plus'
import { fetchOptions, type Option, type Catalog } from './api'
import { useQuery } from './use-query'
const { catalog } = defineProps<{
    catalog: Catalog
    label: string
    selected: string
    name?: string
}>()
const emit = defineEmits<{ select: [option: Option] }>()
const query = ref(''),
    page = ref(1),
    visible = ref(false)
const { data, error, loading, refresh } = useQuery((signal) =>
    visible.value
        ? fetchOptions(catalog, query.value, page.value, signal)
        : undefined
)
function search(value: string) {
    query.value = value
    page.value = 1
}
function open(show: boolean) {
    visible.value = show
    if (show) search('')
}
function choose(id: string) {
    const item = data.value?.items.find((o) => o.id === id)
    if (item) emit('select', item)
}
</script>
<style scoped>
.ont-empty {
    padding: 12px;
    color: var(--el-text-color-secondary);
}
</style>
