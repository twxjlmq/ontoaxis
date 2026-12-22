<template>
    <type-workspace
        v-if="editor"
        :id="editor.id"
        :dataset-id="editor.datasetId"
        :revision="editor.revision"
        :auto-sync="autoSync"
        @auto-sync-consumed="emit('autoSyncConsumed')"
        @knowledge="(id, property) => emit('knowledge', id, property)"
        @close="close" />
    <ont-list-page
        v-else
        v-model="query"
        title="对象类型"
        description="管理对象的属性、主键、标题键和数据来源。"
        search-label="搜索对象类型"
        search-placeholder="搜索名称、API 名称或说明"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-select
                v-model="status"
                clearable
                aria-label="状态"
                placeholder="全部状态"
                style="width: 126px"
                @change="search">
                <el-option
                    v-for="(name, key) in statuses"
                    :key="key"
                    :label="name"
                    :value="key" />
            </el-select>
            <el-select
                v-model="visibility"
                clearable
                aria-label="可见性"
                placeholder="全部可见性"
                style="width: 142px"
                @change="search">
                <el-option
                    v-for="(name, key) in visibilities"
                    :key="key"
                    :label="name"
                    :value="key" />
            </el-select>
            <el-button
                v-if="create"
                type="primary"
                @click="editor = {}">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建对象类型
            </el-button>
        </template>
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="
                applied || status || visibility
                    ? '没有符合条件的对象类型'
                    : '尚未创建对象类型'
            ">
            <column
                min-width="222"
                label="对象类型">
                <template #default="{ row }">
                    <div class="type-name">
                        <span class="type-glyph">
                            <span
                                class="type-icon"
                                :style="{
                                    color:
                                        row.color || 'var(--el-color-primary)',
                                }">
                                <ont-icon :name="row.icon || 'lucide:box'" />
                            </span>
                            <sync-icon :active="row.syncing" />
                        </span>
                        <div>
                            <el-button
                                type="primary"
                                link
                                @click="editor = { id: row.id }">
                                {{ row.name }}
                            </el-button>
                            <div class="type-api">{{ row.code }}</div>
                        </div>
                    </div>
                </template>
            </column>
            <column
                label="状态"
                width="106">
                <template #default="{ row }">
                    <el-tag
                        effect="light"
                        :type="
                            row.status === 'ACTIVE'
                                ? 'success'
                                : row.status === 'DEPRECATED'
                                  ? 'warning'
                                  : 'info'
                        ">
                        {{ statuses[row.status] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="可见性"
                width="103">
                <template #default="{ row }">
                    {{ visibilities[row.visibility] }}
                </template>
            </column>
            <column
                label="说明"
                min-width="165"
                prop="description"
                show-overflow-tooltip />
            <column
                label="负责人"
                width="116"
                prop="owner"
                show-overflow-tooltip />
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                :width="can('wiki:article:read') ? 165 : 80">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="editor = { id: row.id }">
                            详情
                        </el-button>
                        <el-button
                            v-if="can('wiki:article:read')"
                            link
                            type="primary"
                            @click="emit('knowledge', row.id)">
                            相关知识
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
    ElTableColumn,
    ElTag,
    ElButton,
    ElSelect,
    ElOption,
} from 'element-plus'
import {
    OntRecordColumns,
    OntDataTable,
    OntIcon,
    OntListPage,
    OntRowActions,
    usePermissions,
} from '@ontoaxis/ui'
import { path, findTypes, message, type Summary } from './api'
import { statuses, visibilities } from './rules'
import SyncIcon from '../sync/sync-icon.vue'
import TypeWorkspace from './type-workspace.vue'
defineOptions({ name: 'ObjectTypesPage' })
const { id, datasetId, revision, autoSync } = defineProps<{
    id?: string
    datasetId?: string
    revision?: number
    autoSync?: boolean
}>()
const emit = defineEmits<{
    consumed: []
    autoSyncConsumed: []
    closed: []
    knowledge: [id: string, property?: string]
}>()
const { canOperate, can } = usePermissions()
const create = computed(() => canOperate(path, 'create'))
const editor = ref<
    { id?: string; datasetId?: string; revision?: number } | undefined
>(id ? { id } : undefined)
const Column = ElTableColumn<Summary>
const status = ref(''),
    visibility = ref('')
const rows = ref<Summary[]>([])
const page = ref(1),
    total = ref(0),
    query = ref(''),
    error = ref(''),
    loading = ref(false)
let controller: AbortController | undefined,
    applied = '',
    syncTimer: ReturnType<typeof setTimeout> | undefined
async function load(target: number, background = false) {
    if (background && loading.value) return
    controller?.abort()
    const current = (controller = new AbortController())
    if (!background) loading.value = true
    error.value = ''
    try {
        const result = await findTypes(
            applied,
            target,
            current.signal,
            status.value || '',
            visibility.value || ''
        )
        if (current.signal.aborted) return
        if (!result.items.length && target > 1) {
            void load(1)
            return
        }
        rows.value = result.items
        page.value = target
        total.value = result.total
    } catch (e) {
        if (!current.signal.aborted && !background) {
            error.value = message(e)
            rows.value = []
            total.value = 0
        }
    } finally {
        if (controller === current) {
            if (!background) loading.value = false
            scheduleSyncRefresh()
        }
    }
}
function scheduleSyncRefresh() {
    clearTimeout(syncTimer)
    if (!rows.value.some((row) => row.syncing)) return
    syncTimer = setTimeout(() => {
        if (
            !editor.value &&
            !loading.value &&
            document.visibilityState === 'visible'
        )
            void load(page.value, true)
        else scheduleSyncRefresh()
    }, 2500)
}
function refreshVisible() {
    if (
        !editor.value &&
        !loading.value &&
        document.visibilityState === 'visible'
    )
        void load(page.value, true)
}
function search() {
    applied = query.value.trim()
    void load(1)
}
function close() {
    editor.value = undefined
    if (id) {
        emit('closed')
        return
    }
    void load(page.value)
}
watch(
    () => datasetId,
    (value) => {
        if (
            value &&
            create.value &&
            can('dataset:definition:read') &&
            !editor.value &&
            revision &&
            Number.isSafeInteger(revision) &&
            revision > 0
        ) {
            editor.value = { datasetId: value, revision }
            emit('consumed')
        }
    },
    { immediate: true }
)
watch(
    () => id,
    (value) => {
        if (value) editor.value = { id: value }
        else if (!editor.value) void load(1)
    }
)
onMounted(() => {
    if (!editor.value) void load(1)
    document.addEventListener('visibilitychange', refreshVisible)
    window.addEventListener('focus', refreshVisible)
})
onBeforeUnmount(() => {
    controller?.abort()
    clearTimeout(syncTimer)
    document.removeEventListener('visibilitychange', refreshVisible)
    window.removeEventListener('focus', refreshVisible)
})
</script>
<style scoped>
.type-name {
    display: flex;
    align-items: center;
    gap: 12px;
}
.type-glyph {
    display: flex;
    align-items: center;
    gap: 4px;
    flex: 0 0 auto;
}
.type-name > div {
    min-width: 0;
    overflow-wrap: anywhere;
}
.type-name :deep(.el-button) {
    max-width: 100%;
    white-space: normal;
    text-align: left;
}
.type-icon {
    display: grid;
    place-items: center;
    flex: 0 0 36px;
    height: 36px;
    border-radius: 10px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    font-size: 20px;
}
.type-api {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    margin-top: 4px;
}
</style>
