<template>
    <section>
        <h2>菜单管理</h2>
        <p>菜单只控制导航展示，功能授权在角色管理中维护。</p>
        <el-button
            :loading="loading"
            @click="load"
            >刷新菜单</el-button
        ><el-button
            type="primary"
            :disabled="loading || failed"
            @click="
                () => {
                    editing = null
                    showEditor = true
                }
            "
            >新增菜单</el-button
        >
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <p
            v-if="loading"
            role="status"
        >
            正在加载菜单…
        </p>
        <el-table
            v-else
            :data="tree"
            row-key="id"
            default-expand-all
            empty-text="暂无菜单"
            ><el-table-column
                prop="name"
                label="名称"
                min-width="180"
            /><el-table-column label="类型"
                ><template #default="scope">{{
                    menu(scope.row).kind === 'DIRECTORY' ? '目录' : '页面入口'
                }}</template></el-table-column
            ><el-table-column
                prop="icon"
                label="图标"
            /><el-table-column
                prop="sortOrder"
                label="排序"
            /><el-table-column label="状态"
                ><template #default="scope">{{
                    menu(scope.row).enabled ? '启用' : '停用'
                }}</template></el-table-column
            ><el-table-column
                label="操作"
                min-width="160"
                ><template #default="scope"
                    ><el-button
                        :disabled="busy || failed"
                        @click="
                            () => {
                                editing = menu(scope.row)
                                showEditor = true
                            }
                        "
                        >编辑</el-button
                    ><el-button
                        type="danger"
                        :disabled="busy || failed"
                        @click="remove(menu(scope.row))"
                        >删除</el-button
                    ></template
                ></el-table-column
            ></el-table
        >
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
            "
        />
    </section>
</template>
<script lang="ts" setup>
import { menu } from './api/management'
import { ref, computed, onMounted } from 'vue'
import {
    ElButton,
    ElAlert,
    ElTable,
    ElTableColumn,
    ElMessageBox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/kernel'
import {
    fetchMenus,
    fetchEntries,
    deleteMenu,
    type Menu,
    type Entry,
} from './api/management'
import MenuEditor from './menu-editor.vue'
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
