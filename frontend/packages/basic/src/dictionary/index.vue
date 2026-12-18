<template>
    <ont-list-page
        v-model="query"
        title="字典管理"
        description="展开节点查看下级。停用节点后，整条分支不再可选。"
        search-label="搜索字典"
        search-placeholder="输入根字典编码或名称"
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
            row-key="id"
            :expand-row-keys="expanded"
            @expand-change="toggle"
            empty-text="暂无字典">
            <dictionary-column
                prop="name"
                label="字典名称"
                min-width="240">
                <template #default="{ row }">
                    <el-button
                        v-if="row.hasChildren && !row.children?.length"
                        :aria-label="'展开' + row.name"
                        link
                        type="primary"
                        :loading="row.loading"
                        @click="loadChildren(row)">
                        <ont-icon name="lucide:chevron-right" />
                    </el-button>
                    {{ row.name }}
                    <el-button
                        v-if="row.more && expanded.includes(row.id)"
                        link
                        type="primary"
                        :loading="row.loading"
                        @click="loadChildren(row, true)">
                        加载更多下级
                    </el-button>
                </template>
            </dictionary-column>
            <dictionary-column
                prop="code"
                label="编码"
                min-width="138"
                show-overflow-tooltip />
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
            <ont-record-columns />
            <dictionary-column
                label="操作"
                :width="actionWidth">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            v-if="canOperate(dictionaryPath, 'create')"
                            link
                            type="primary"
                            :disabled="busy || row.loading"
                            @click="openEditor(null, row)">
                            <template #icon>
                                <ont-icon name="lucide:plus" />
                            </template>
                            新增下级
                        </el-button>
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
                            @click="
                                openEditor(row, nodes.get(row.parentId ?? ''))
                            ">
                            <template #icon>
                                <ont-icon name="lucide:square-pen" />
                            </template>
                            编辑
                        </el-button>

                        <el-button
                            v-if="canOperate(dictionaryPath, 'delete')"
                            link
                            type="danger"
                            :disabled="busy || !!row.hasChildren"
                            :title="
                                row.hasChildren
                                    ? '请先移动或删除下级节点'
                                    : undefined
                            "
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
                :sibling-count="siblingCount"
                :parent="parent"
                :parents="parents"
                @close="showEditor = false"
                @saved="handleSaved" />
            <dictionary-view
                v-if="viewing"
                :dictionary="viewing"
                @close="viewing = null" />
            <ont-confirm-dialog
                v-if="pending"
                title="删除字典"
                :message="`确认删除字典“${pending.name}”？有下级的节点不能直接删除。`"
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
    OntRecordColumns,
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
type TreeNode = Dictionary & {
    children?: TreeNode[]
    request?: symbol
    loading?: boolean
    more?: boolean
    page?: number
}
const DictionaryColumn = ElTableColumn<TreeNode>
const expanded = ref<string[]>([])
const parent = ref<TreeNode | null>(null)
const nodes = computed(() => {
    const index = new Map<string, TreeNode>()
    const pending = [...items.value]
    while (pending.length) {
        const node = pending.pop()!
        index.set(node.id, node)
        if (node.children) pending.push(...node.children)
    }
    return index
})
const parents = computed(() => {
    if (!parent.value || !editing.value) return []
    let root = parent.value
    while (root.parentId) root = nodes.value.get(root.parentId)!
    const options: { id: string; label: string }[] = []
    const pending = [{ node: root, prefix: '' }]
    while (pending.length) {
        const { node, prefix } = pending.pop()!
        if (node.id === editing.value.id) continue
        const label = prefix + node.name + ' (' + node.code + ')'
        options.push({ id: node.id, label })
        for (const child of node.children ?? []) {
            pending.push({ node: child, prefix: label + ' / ' })
        }
    }
    return options
})
const { canOperate } = usePermissions()
const items = ref<TreeNode[]>([])
const total = ref(0)
const query = ref('')
const page = ref(1)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const editing = ref<Dictionary | null>(null)
const showEditor = ref(false)
const siblingCount = ref(0)
const viewing = ref<Dictionary | null>(null)
const pending = ref<Dictionary | null>(null)
const actionWidth = computed(
    () =>
        90 +
        (canOperate(dictionaryPath, 'create') ? 100 : 0) +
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
        expanded.value = []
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
function toggle(row: TreeNode, open: boolean) {
    expanded.value = expanded.value.filter((id) => id !== row.id)
    if (open) expanded.value.push(row.id)
}
async function loadChildren(row: TreeNode, append = false) {
    if (row.loading && append) return
    const request = sequence
    const token = Symbol()
    row.request = token
    row.loading = true
    try {
        const next = append ? (row.page ?? 0) + 1 : 1
        const result = await fetchDictionaries('', next, row.id)
        if (request !== sequence || row.request !== token) return
        row.children = [
            ...(append ? (row.children ?? []) : []),
            ...result.items,
        ]
        row.page = next
        row.more = row.children.length < result.total
        row.hasChildren = result.total > 0
        toggle(row, row.hasChildren)
    } catch (e) {
        if (request === sequence && row.request === token)
            ElMessage.error(failureMessage(e))
    } finally {
        if (row.request === token) row.loading = false
    }
}
async function openEditor(value: Dictionary | null, upper?: TreeNode) {
    if (busy.value || loading.value) return
    if (!value) {
        // 只有未筛选的根列表才可直接复用分页总数。
        siblingCount.value = total.value
        if (upper || filter || error.value) {
            const request = sequence
            busy.value = true
            try {
                const siblings = await fetchDictionaries('', 1, upper?.id)
                if (request !== sequence) return
                siblingCount.value = siblings.total
            } catch (e) {
                ElMessage.error(failureMessage(e))
                return
            } finally {
                busy.value = false
            }
        }
    }
    parent.value = upper ?? null
    editing.value = value
    showEditor.value = true
}
async function handleSaved(saved: Dictionary) {
    showEditor.value = false
    ElMessage.success('字典已保存')
    if (saved.parentId && saved.parentId === parent.value?.id) {
        await loadChildren(parent.value)
    } else if (!editing.value) {
        query.value = ''
        search()
    } else await load()
}
async function confirmAction() {
    if (!pending.value || busy.value) return
    const row = pending.value
    pending.value = null
    if (!canOperate(dictionaryPath, 'delete')) return
    busy.value = true
    try {
        await deleteDictionary(row)
        const upper = nodes.value.get(row.parentId ?? '')
        if (!upper && items.value.length === 1 && page.value > 1) page.value--
        ElMessage.success('字典已删除')
        if (upper) await loadChildren(upper)
        else await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
