<template>
    <ont-list-page
        v-model="query"
        title="字典管理"
        description="保存后更新展示选项。计算使用已发布的固定版本，停用选项仍可在历史中查看。"
        search-label="搜索字典"
        search-placeholder="输入字典编码或名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @retry="load"
        @page-change="changePage">
        <template #actions>
            <el-button
                v-if="canOperate(dictionaryPath, 'create')"
                type="primary"
                :disabled="busy || loading"
                @click="openEditor(null)">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新增字典
            </el-button>
        </template>
        <ont-data-table
            :data="items"
            empty-text="暂无字典">
            <dictionary-column
                prop="name"
                label="字典名称"
                min-width="150"
                show-overflow-tooltip />
            <dictionary-column
                prop="code"
                label="编码"
                min-width="138"
                show-overflow-tooltip />
            <dictionary-column
                label="字典项"
                width="85">
                <template #default="{ row }">
                    {{ row.items.length }} 项
                </template>
            </dictionary-column>
            <dictionary-column
                label="状态"
                width="86">
                <template #default="{ row }">
                    <ont-status-tag :enabled="row.enabled" />
                </template>
            </dictionary-column>
            <dictionary-column
                label="发布版本"
                min-width="132">
                <template #default="{ row }">
                    <span v-if="!row.publishedVersion">未发布</span>
                    <span v-else>
                        V{{ row.publishedVersion
                        }}{{
                            row.version > row.publishedVersion
                                ? ' · 有修改'
                                : ''
                        }}
                    </span>
                </template>
            </dictionary-column>
            <dictionary-column
                prop="sortOrder"
                label="排序"
                width="72" />
            <dictionary-column
                label="操作"
                :width="actionWidth">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="viewing = row">
                            <template #icon>
                                <ont-icon name="lucide:eye" />
                            </template>
                            查看
                        </el-button>
                        <el-button
                            v-if="canOperate(dictionaryPath, 'update')"
                            link
                            type="primary"
                            :disabled="busy"
                            @click="openEditor(row)">
                            <template #icon>
                                <ont-icon name="lucide:square-pen" />
                            </template>
                            编辑
                        </el-button>
                        <el-button
                            v-if="canOperate(dictionaryPath, 'publish')"
                            link
                            type="primary"
                            :disabled="busy || !canPublish(row)"
                            @click="pending = { action: 'publish', row }">
                            <template #icon>
                                <ont-icon name="lucide:upload" />
                            </template>
                            发布
                        </el-button>
                        <el-button
                            v-if="canOperate(dictionaryPath, 'delete')"
                            link
                            type="danger"
                            :disabled="busy || row.publishedVersion > 0"
                            @click="pending = { action: 'delete', row }">
                            <template #icon>
                                <ont-icon name="lucide:trash" />
                            </template>
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </dictionary-column>
        </ont-data-table>
        <template #overlays>
            <dictionary-editor
                v-if="
                    showEditor &&
                    canOperate(dictionaryPath, editing ? 'update' : 'create')
                "
                :value="editing"
                @close="showEditor = false"
                @saved="handleSaved" />
            <dictionary-view
                v-if="viewing"
                :dictionary="viewing"
                @close="viewing = null" />
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.action === 'publish' ? '发布字典' : '删除字典'"
                :message="
                    pending.action === 'publish'
                        ? `发布“${pending.row.name}”的当前内容？已发布的字典及选项只能停用，不能删除。`
                        : `确认删除字典“${pending.row.name}”及其全部选项？`
                "
                :confirm-icon="
                    pending.action === 'publish'
                        ? 'lucide:upload'
                        : 'lucide:trash'
                "
                :confirm-text="
                    pending.action === 'publish' ? '确认发布' : '确认删除'
                "
                @close="pending = null"
                @confirm="confirmAction" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue'
import { ElButton, ElTableColumn, ElMessage } from 'element-plus'
import {
    OntIcon,
    OntConfirmDialog,
    OntDataTable,
    OntListPage,
    OntRowActions,
    OntStatusTag,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    dictionaryPath,
    fetchDictionaries,
    publishDictionary,
    deleteDictionary,
    type Dictionary,
} from './api'
import DictionaryEditor from './edit.vue'
import DictionaryView from './view.vue'

defineOptions({ name: 'OntDictionariesPage' })
const DictionaryColumn = ElTableColumn<Dictionary>
const { canOperate } = usePermissions()
const items = ref<Dictionary[]>([])
const total = ref(0)
const query = ref('')
const page = ref(1)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const editing = ref<Dictionary | null>(null)
const showEditor = ref(false)
const viewing = ref<Dictionary | null>(null)
const pending = ref<{ action: 'delete' | 'publish'; row: Dictionary } | null>(
    null
)
const actionWidth = computed(
    () =>
        90 +
        ['update', 'publish', 'delete'].filter((action) =>
            canOperate(dictionaryPath, action)
        ).length *
            68
)
let sequence = 0
let filter = ''
async function load() {
    const request = ++sequence
    loading.value = true
    error.value = ''
    try {
        const result = await fetchDictionaries(filter, page.value)
        if (request !== sequence) return
        items.value = result.items
        total.value = result.total
    } catch (e) {
        if (request === sequence) {
            items.value = []
            total.value = 0
            error.value = failureMessage(e)
        }
    } finally {
        if (request === sequence) loading.value = false
    }
}
function search() {
    filter = query.value.trim()
    changePage(1)
}
function changePage(next: number) {
    page.value = next
    void load()
}
function canPublish(row: Dictionary) {
    return (
        row.enabled &&
        (!row.publishedVersion || row.version > row.publishedVersion) &&
        row.items.some((item) => item.enabled)
    )
}
function openEditor(value: Dictionary | null) {
    editing.value = value
    showEditor.value = true
}
function handleSaved() {
    showEditor.value = false
    ElMessage.success('字典已保存')
    if (!editing.value) {
        query.value = ''
        search()
    } else void load()
}
async function confirmAction() {
    if (!pending.value || busy.value) return
    const { action, row } = pending.value
    pending.value = null
    if (!canOperate(dictionaryPath, action)) return
    busy.value = true
    try {
        if (action === 'delete') {
            await deleteDictionary(row)
            if (items.value.length === 1 && page.value > 1) page.value--
            ElMessage.success('字典已删除')
        } else {
            const saved = await publishDictionary(row)
            ElMessage.success(`已发布版本 V${saved.publishedVersion}`)
        }
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
