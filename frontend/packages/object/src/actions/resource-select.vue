<template>
    <el-select
        :model-value="value || undefined"
        :filterable="!pagedOnly"
        :remote="!pagedOnly"
        clearable
        :loading="loading"
        :remote-method="search"
        :placeholder="placeholder"
        :aria-label="placeholder"
        @change="choose">
        <el-option
            v-for="row in options"
            :key="row.id"
            :label="row.name"
            :value="row.id" />
        <template
            #footer
            v-if="total > 20">
            <el-pagination
                layout="prev,slot,next"
                size="small"
                :total="total"
                :current-page="page"
                :page-size="20"
                @current-change="load">
                {{ page }}
            </el-pagination>
        </template>
    </el-select>
    <el-alert
        v-if="error"
        type="error"
        :title="error"
        :closable="false">
        <el-button
            link
            @click="load(page)">
            重试
        </el-button>
    </el-alert>
</template>
<script lang="ts" setup generic="T extends { id: string; name: string }">
import { computed } from 'vue'
import {
    ElSelect,
    ElOption,
    ElPagination,
    ElAlert,
    ElButton,
} from 'element-plus'
import { useObjectPage } from '../use-object-page'
const { placeholder, value, label, query } = defineProps<{
    placeholder: string
    value: string
    label?: string
    pagedOnly?: boolean
    query: (
        text: string,
        page: number,
        signal: AbortSignal
    ) => Promise<{ items: T[]; total: number }>
}>()
const emit = defineEmits<{ change: [item: T | undefined] }>()
let keyword = ''
const { rows, total, error, load, page, loading } = useObjectPage((p, s) =>
    query(keyword, p, s)
)
const options = computed(() =>
    value && label && !rows.value.some((r) => r.id === value)
        ? [{ id: value, name: label }, ...rows.value]
        : rows.value
)
function search(text: string) {
    keyword = text.trim()
    void load()
}
function choose(id: string | undefined) {
    if (id !== value)
        emit(
            'change',
            rows.value.find((row) => row.id === id)
        )
}
</script>
