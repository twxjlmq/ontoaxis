<template>
    <el-form-item
        label="对照词条"
        required>
        <el-select
            v-model="id"
            aria-label="对照词条"
            placeholder="搜索其他生效词条"
            clearable
            filterable
            remote
            :remote-method="search"
            :loading="loading"
            no-data-text="暂无其他匹配的生效词条">
            <el-option
                v-for="row in choices"
                :key="row.id"
                :value="row.id"
                :label="row.title + ' · V' + row.release" />
            <template
                v-if="result && result.total > 20"
                #footer>
                <el-pagination
                    v-model:current-page="page"
                    :page-size="20"
                    :total="result.total"
                    layout="prev,pager,next"
                    size="small" />
            </template>
        </el-select>
        <small v-if="reading">正在加载对照版本…</small>
        <el-alert
            v-if="error || problem"
            type="error"
            :title="error || problem"
            :closable="false">
            <el-button
                link
                @click="error ? load() : retry()">
                重试
            </el-button>
        </el-alert>
    </el-form-item>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElSelect,
    ElOption,
    ElPagination,
    ElAlert,
    ElButton,
    ElFormItem,
} from 'element-plus'
import { fetchArticles, fetchArticle, type Detail } from './api'
import { useQuery } from './use-query'
const props = defineProps<{ exclude: string }>()
const selected = defineModel<Detail>()
const q = ref(''),
    page = ref(1),
    id = ref('')
function search(value: string) {
    q.value = value.trim()
    page.value = 1
    id.value = ''
}
const {
    data: result,
    error,
    load,
    loading,
} = useQuery(
    () => [q.value, page.value],
    (signal) =>
        fetchArticles({ published: 'true', q: q.value }, page.value, signal)
)
const choices = computed(() =>
    result.value?.items.filter((row) => row.id !== props.exclude && row.release)
)
const current = computed(() =>
    choices.value?.find((row) => row.id === id.value)
)
const {
    data,
    error: problem,
    load: retry,
    loading: reading,
} = useQuery(
    () => current.value,
    async (signal) => {
        const row = current.value
        if (row) {
            const article = await fetchArticle(row.id, row.release, signal)
            if (
                article.summary.id !== row.id ||
                article.summary.release !== row.release
            )
                throw new Error('Wiki release mismatch')
            return article
        }
    }
)
watch(data, (value) => (selected.value = value))
</script>
