<template>
    <ont-list-page
        title="菜单管理"
        description="管理应用、分组与页面导航；功能权限在角色管理中配置。"
        :loading="loading"
        loading-text="正在加载菜单…"
        :error="error"
        @retry="load">
        <template #filters>
            <el-alert
                v-if="recovery"
                :type="canRecover ? 'warning' : 'error'"
                :closable="false"
                :title="
                    canRecover
                        ? '菜单配置恢复模式：新增、编辑和删除分别检查当前实际菜单权限，用于修复缺失或不可用的菜单配置。'
                        : '恢复菜单配置需要菜单查看权限和至少一项菜单写入权限。'
                " />
            <a
                v-if="recovery"
                href="/system/menus">
                退出恢复模式
            </a>
            <el-button
                :loading="loading"
                @click="load">
                <ont-icon name="Refresh" />
                <span>刷新菜单</span>
            </el-button>
        </template>
        <template #actions>
            <el-button
                v-if="canManageMenu('create')"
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
                min-width="180">
                <template #default="scope">
                    <span>{{ menu(scope.row).name }}</span>
                    <el-tag
                        v-if="
                            menu(scope.row).menuType === 'PAGE' &&
                            !menu(scope.row).routePath
                        "
                        type="warning"
                        effect="plain">
                        待配置路由
                    </el-tag>
                </template>
            </el-table-column>
            <el-table-column
                label="类型"
                width="100">
                <template #default="scope">
                    {{
                        typeOptions.find(
                            (option) =>
                                option.value === menu(scope.row).menuType
                        )?.label ?? menu(scope.row).menuType
                    }}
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
                            v-if="canManageMenu('update')"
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
                            v-if="canManageMenu('delete')"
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
                v-if="
                    showEditor &&
                    (editing
                        ? canManageMenu('update')
                        : canManageMenu('create'))
                "
                :menu="editing"
                :menus="menus"
                :recovery="recovery"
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
import { ref, computed, onMounted } from 'vue'
import {
    ElButton,
    ElTag,
    ElAlert,
    ElTableColumn,
    ElMessageBox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/platform'
import {
    fetchMenus,
    fetchMenuTypeOptions,
    deleteMenu,
    type Menu,
    type MenuTypeOption,
} from './api'
import MenuEditor from './edit.vue'
import { useMenuCapabilities } from './use-menu-capabilities'

defineOptions({ name: 'OntMenuPage' })

const props = withDefaults(defineProps<{ recovery?: boolean }>(), {
    recovery: false,
})
const { canRecover, canManageMenu } = useMenuCapabilities(() => props.recovery)
const emit = defineEmits<{ 'navigation-changed': [] }>()
const typeOptions = ref<MenuTypeOption[]>([])
const menus = ref<Menu[]>([]),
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
        ;[menus.value, typeOptions.value] = await Promise.all([
            fetchMenus(),
            fetchMenuTypeOptions(),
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
    if (!canManageMenu('delete')) return
    try {
        await ElMessageBox.confirm(`确认删除菜单“${menu.name}”？`, '删除菜单', {
            type: 'warning',
            closeOnClickModal: false,
            confirmButtonText: '确定',
            cancelButtonText: '取消',
        })
    } catch {
        return
    }
    if (!canManageMenu('delete')) return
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
