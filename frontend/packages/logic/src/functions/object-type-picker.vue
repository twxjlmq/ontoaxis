<template>
    <el-form-item
        label="对象类型"
        required
        class="ont-type-field">
        <el-select
            aria-label="对象类型"
            filterable
            remote
            placeholder="搜索已发布的对象类型"
            :model-value="selected"
            :loading="loading"
            :remote-method="search"
            @visible-change="toggle"
            @change="emit('select', $event)">
            <template #label="{ label }">{{ current || label }}</template>
            <el-option
                v-if="selected && !visible"
                :value="selected"
                :label="current || '加载中…'"
                hidden />
            <el-option
                v-for="item in visible ? items : []"
                :key="item.id"
                :label="item.name + ' · ' + item.code"
                :value="item.id"
                :disabled="!item.publishedVersion" />
            <template #empty>
                <el-button
                    v-if="error"
                    text
                    @click="retry++">
                    查询失败，重新加载
                </el-button>
                <span v-else>暂无匹配的对象类型</span>
            </template>
            <template
                v-if="total > 50"
                #footer>
                <el-pagination
                    v-model:current-page="page"
                    :total="total"
                    :page-size="50"
                    layout="prev,pager,next" />
            </template>
        </el-select>
    </el-form-item>
</template>
<script lang="ts" setup>
import { ref, shallowRef, watchEffect } from 'vue'
import {
    ElButton,
    ElFormItem,
    ElOption,
    ElPagination,
    ElSelect,
} from 'element-plus'
import { useObjects } from './use-object-types'
defineProps<{ selected?: string; current?: string }>()
const emit = defineEmits<{ select: [id: string] }>()
const { listTypes } = useObjects()
const visible = ref(false),
    keyword = ref(''),
    page = ref(1),
    retry = ref(0)
const items = shallowRef<Awaited<ReturnType<typeof listTypes>>['items']>([])
const loading = ref(false),
    error = ref(false),
    total = ref(0)
function toggle(open: boolean) {
    visible.value = open
    if (open) search('')
}
function search(value: string) {
    keyword.value = value
    page.value = 1
}
watchEffect((cleanup) => {
    if (!visible.value) return
    void retry.value
    const request = new AbortController()
    cleanup(() => request.abort())
    loading.value = true
    error.value = false
    items.value = []
    listTypes(keyword.value, page.value, request.signal)
        .then((result) => {
            if (request.signal.aborted) return
            items.value = result.items
            total.value = result.total
        })
        .catch(() => {
            if (!request.signal.aborted) error.value = true
        })
        .finally(() => {
            if (!request.signal.aborted) loading.value = false
        })
})
</script>
<style scoped>
.ont-type-field {
    margin-bottom: 0;
}
</style>
