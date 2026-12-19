<template>
    <ont-management-dialog
        title="关联资源"
        :busy="false"
        save-text="添加"
        :save-disabled="!selected || (kind === 'PROPERTY' && !property)"
        @close="emit('close')"
        @save="add">
        <el-form label-position="top">
            <el-form-item
                label="资源类型"
                required>
                <el-select
                    v-model="kind"
                    aria-label="资源类型">
                    <el-option
                        v-for="(title, key) in resources"
                        :key="key"
                        :value="key"
                        :label="title" />
                </el-select>
            </el-form-item>
            <el-form-item
                label="选择资源"
                required>
                <el-select
                    :model-value="selected?.id"
                    filterable
                    remote
                    :loading="loading"
                    :remote-method="search"
                    aria-label="选择资源"
                    placeholder="输入名称或 API 名称"
                    @change="choose">
                    <el-option
                        v-for="option in result?.items"
                        :key="option.id"
                        :value="option.id"
                        :disabled="!option.published"
                        :label="
                            option.label +
                            (option.published ? '' : '（未发布）')
                        " />
                    <template
                        v-if="(result?.total ?? 0) > 20"
                        #footer>
                        <el-pagination
                            v-model:current-page="page"
                            :page-size="20"
                            layout="prev,pager,next"
                            :total="result?.total" />
                    </template>
                </el-select>
            </el-form-item>
            <el-form-item
                v-if="kind === 'PROPERTY' && selected"
                label="属性"
                required>
                <el-select
                    v-model="property"
                    filterable
                    placeholder="选择属性"
                    aria-label="属性"
                    :loading="reading">
                    <el-option
                        v-for="p in detail?.fields"
                        :key="p.code"
                        :value="p.code"
                        :label="p.name + ' · ' + p.code" />
                </el-select>
            </el-form-item>
            <el-alert
                v-if="error || issue"
                :title="error || issue"
                type="error"
                :closable="false">
                <el-button
                    link
                    @click="error ? load() : reload()">
                    重试
                </el-button>
            </el-alert>
        </el-form>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElPagination,
    ElAlert,
    ElButton,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { findResources, fetchResource, resources, type Reference } from './api'
import { useQuery } from './use-query'
const emit = defineEmits<{ add: [value: Reference]; close: [] }>()
const kind = ref<keyof typeof resources>('OBJECT')
const page = ref(1),
    query = ref(''),
    property = ref('')
const selected = ref<{ id: string; label: string }>()
const {
    data: result,
    loading,
    error,
    load,
} = useQuery(
    () => [kind.value, page.value, query.value],
    (s) => findResources(kind.value, query.value, page.value, s)
)
const {
    data: detail,
    loading: reading,
    error: issue,
    load: reload,
} = useQuery(
    () => [kind.value, selected.value],
    async (s) => {
        if (kind.value === 'PROPERTY' && selected.value)
            return fetchResource(kind.value, selected.value.id, s)
    }
)
watch(kind, () => {
    selected.value = undefined
    property.value = ''
    search('')
})
function search(q: string) {
    query.value = q.trim()
    page.value = 1
}
function choose(id: string) {
    selected.value = result.value?.items.find((x) => x.id === id)
    property.value = ''
}
function add() {
    if (selected.value)
        emit('add', {
            kind: kind.value,
            refId: selected.value.id,
            property: property.value,
        })
}
</script>
