<template>
    <ont-list-page
        v-model="query"
        title="字典管理"
        description="管理字典及多层字典项，保存后立即生效。"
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
                            v-if="canOperate(dictionaryPath, 'delete')"
                            link
                            type="danger"
                            :disabled="busy"
                            @click="pending = row">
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
                title="删除字典"
                :message="`确认删除字典“${pending.name}”及其全部选项？`"
                confirm-icon="lucide:trash"
                confirm-text="确认删除"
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
const pending = ref<Dictionary | null>(null)
const actionWidth = computed(
    () =>
        90 +
        ['update', 'delete'].filter((action) =>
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
    const row = pending.value
    pending.value = null
    if (!canOperate(dictionaryPath, 'delete')) return
    busy.value = true
    try {
        await deleteDictionary(row)
        if (items.value.length === 1 && page.value > 1) page.value--
        ElMessage.success('字典已删除')
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
