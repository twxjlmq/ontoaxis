<template>
    <ont-management-dialog
        :title="'预览对象 · ' + resource.name"
        width="min(94vw,940px)"
        description="按当前对象查看权限查询，预览值不会保存到画布。"
        @close="emit('close')">
        <form
            class="ont-preview-search"
            @submit.prevent="search">
            <el-input
                v-model="keyword"
                aria-label="搜索对象"
                maxlength="128"
                clearable
                placeholder="输入对象标题或主键" />
            <el-button
                native-type="submit"
                type="primary">
                查询
            </el-button>
        </form>
        <div class="ont-preview-body">
            <el-skeleton
                v-if="loading"
                animated
                :rows="5" />
            <el-alert
                v-else-if="error"
                :title="error"
                type="error"
                :closable="false">
                <el-button
                    link
                    @click="load(page)">
                    重试
                </el-button>
            </el-alert>
            <ont-data-table
                v-else
                :data="items"
                size="small"
                empty-text="暂无可见对象"
                row-key="id">
                <column
                    label="对象标题"
                    min-width="160"
                    fixed="left"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{ row.title || row.businessKey }}
                    </template>
                </column>
                <column
                    label="业务主键"
                    prop="businessKey"
                    min-width="128"
                    show-overflow-tooltip />
                <column
                    v-for="code in fields"
                    :key="code"
                    :label="code"
                    min-width="130"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        {{
                            Object.hasOwn(row.properties, code)
                                ? row.properties[code]
                                : '—'
                        }}
                    </template>
                </column>
            </ont-data-table>
        </div>
        <template #footer>
            <el-pagination
                v-if="!error"
                size="small"
                :current-page="page"
                :page-size="size"
                :total="total"
                :pager-count="5"
                layout="total, prev, pager, next"
                @current-change="load" />
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElInput,
    ElButton,
    ElSkeleton,
    ElAlert,
    ElPagination,
    ElTableColumn,
} from 'element-plus'
import { OntManagementDialog, OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'
import type { Resource } from './api'
type Instance = components['schemas']['ObjectInstanceVO']
const { resource } = defineProps<{ resource: Resource }>()
const emit = defineEmits<{ close: [] }>()
const Column = ElTableColumn<Instance>
const size = 10
const keyword = ref('')
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const error = ref('')
const items = shallowRef<Instance[]>([])
const fields = computed(() =>
    (resource.properties ?? []).filter((code) =>
        items.value.some((row) => Object.hasOwn(row.properties, code))
    )
)
let applied = ''
let active: AbortController | undefined
function search() {
    applied = keyword.value.trim()
    void load(1)
}
async function load(next: number) {
    active?.abort()
    active = new AbortController()
    const { signal } = active
    page.value = next
    items.value = []
    loading.value = true
    error.value = ''
    try {
        const { objectWorkshopBindings } = await import('@ontoaxis/object')
        if (signal.aborted) return
        const result = await objectWorkshopBindings.queryObjects(
            resource.id,
            {
                search: applied,
                filters: [],
                sort: '',
                descending: true,
                page: next,
                pageSize: size,
            },
            signal
        )
        if (signal.aborted) return
        if (next > 1 && !result.items.length) return void load(1)
        items.value = result.items
        total.value = result.total
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => active?.abort())
void load(1)
</script>
<style scoped>
.ont-preview-search {
    display: flex;
    gap: 10px;
    margin-bottom: 16px;
    max-width: 420px;
}
.ont-preview-body {
    height: min(48dvh, 410px);
    overflow: auto;
}
</style>
