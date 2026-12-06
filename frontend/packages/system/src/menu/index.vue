<template>
    <ont-list-page
        title="菜单管理"
        description="管理应用、分组与页面导航；功能权限在角色管理中配置。"
        :loading="loading"
        loading-text="正在加载菜单…"
        :error="error"
        @retry="load">
        <template #filters>
            <el-button
                :loading="loading"
                @click="load">
                <ont-icon name="Refresh" />
                <span>刷新菜单</span>
            </el-button>
        </template>
        <template #actions>
            <el-button
                type="primary"
                :disabled="loading || failed"
                @click="
                    () => {
                        editing = null
                        showEditor = true
                    }
                ">
                新增菜单
            </el-button>
        </template>
        <ont-data-table
            :data="tree"
            row-key="id"
            default-expand-all
            empty-text="暂无菜单">
            <el-table-column
                prop="name"
                label="名称"
                min-width="180" />
            <el-table-column
                label="类型"
                width="100">
                <template #default="scope">
                    {{ menuNodeLabels[getMenuNodeType(menu(scope.row))] }}
                </template>
            </el-table-column>
            <el-table-column
                label="图标"
                width="72">
                <template #default="scope">
                    <ont-icon :name="menu(scope.row).icon" />
                </template>
            </el-table-column>
            <el-table-column
                prop="sortOrder"
                align="center"
                label="排序"
                width="80" />
            <el-table-column
                label="状态"
                width="110">
                <template #default="scope">
                    <ont-status-tag :enabled="menu(scope.row).enabled" />
                </template>
            </el-table-column>
            <el-table-column
                label="操作"
                width="140">
                <template #default="scope">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            :disabled="busy || failed"
                            @click="
                                () => {
                                    editing = menu(scope.row)
                                    showEditor = true
                                }
                            ">
                            编辑
                        </el-button>
                        <el-button
                            link
                            type="danger"
                            :disabled="busy || failed"
                            @click="remove(menu(scope.row))">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </el-table-column>
        </ont-data-table>
        <template #footer>共 {{ menus.length }} 项菜单</template>
        <template #overlays>
            <menu-editor
                v-if="showEditor"
                :menu="editing"
                :menus="menus"
                :entries="entries"
                @close="showEditor = false"
                @saved="
                    () => {
                        showEditor = false
                        load()
                        $emit('navigation-changed')
                    }
                " />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { menu } from './api'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntStatusTag,
} from '@ontoaxis/ui'
import { getMenuNodeType, menuNodeLabels } from './node-type'
import { ref, computed, onMounted } from 'vue'
import { ElButton, ElTableColumn, ElMessageBox } from 'element-plus'
import { failureMessage } from '@ontoaxis/platform'
import {
    fetchMenus,
    fetchEntries,
    deleteMenu,
    type Menu,
    type Entry,
} from './api'
import MenuEditor from './edit.vue'

defineOptions({ name: 'OntMenuPage' })

const emit = defineEmits<{ 'navigation-changed': [] }>()
const menus = ref<Menu[]>([]),
    entries = ref<Entry[]>([]),
    loading = ref(false),
    busy = ref(false),
    failed = ref(false),
    error = ref(''),
    showEditor = ref(false),
    editing = ref<Menu | null>(null)
type Node = Menu & { children: Node[] }
const tree = computed(() => {
    function children(parentId: string | null, seen: Set<string>): Node[] {
        return menus.value
            .filter((m) => m.parentId === parentId && !seen.has(m.id))
            .sort(
                (a, b) => a.sortOrder - b.sortOrder || a.id.localeCompare(b.id)
            )
            .map((m) => ({
                ...m,
                children: children(m.id, new Set([...seen, m.id])),
            }))
    }
    return children(null, new Set())
})
async function load() {
    loading.value = true
    failed.value = false
    error.value = ''
    try {
        ;[menus.value, entries.value] = await Promise.all([
            fetchMenus(),
            fetchEntries(),
        ])
    } catch (e) {
        failed.value = true
        menus.value = []
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function remove(menu: Menu) {
    try {
        await ElMessageBox.confirm(`确认删除菜单“${menu.name}”？`, '删除菜单', {
            type: 'warning',
            confirmButtonText: '确定',
            cancelButtonText: '取消',
        })
    } catch {
        return
    }
    busy.value = true
    try {
        await deleteMenu(menu)
        await load()
        emit('navigation-changed')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
