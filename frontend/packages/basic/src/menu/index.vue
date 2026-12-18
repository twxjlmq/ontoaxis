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
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新菜单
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
                <template #icon><ont-icon name="lucide:plus" /></template>
                新增菜单
            </el-button>
        </template>
        <ont-data-table
            :data="tree"
            row-key="id"
            default-expand-all
            empty-text="暂无菜单">
            <menu-column
                prop="name"
                label="名称"
                min-width="180">
                <template #default="{ row }">
                    <span>{{ row.name }}</span>
                    <el-tag
                        v-if="row.menuType === 'PAGE' && !row.routePath"
                        type="warning"
                        effect="plain">
                        待配置路由
                    </el-tag>
                </template>
            </menu-column>
            <menu-column
                label="类型"
                width="100">
                <template #default="{ row }">
                    {{
                        typeOptions.find(
                            (option) => option.value === row.menuType
                        )?.label ?? row.menuType
                    }}
                </template>
            </menu-column>
            <menu-column
                label="图标"
                width="72">
                <template #default="{ row }">
                    <ont-icon :name="row.icon" />
                </template>
            </menu-column>
            <menu-column
                prop="sortOrder"
                align="center"
                label="排序"
                width="80" />
            <menu-column
                label="状态"
                width="110">
                <template #default="{ row }">
                    <ont-status-tag :enabled="row.enabled" />
                </template>
            </menu-column>
            <ont-record-columns />
            <menu-column
                label="操作"
                width="156">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            v-if="canManageMenu('update')"
                            link
                            type="primary"
                            :disabled="busy || failed"
                            @click="
                                () => {
                                    editing = row
                                    showEditor = true
                                }
                            ">
                            <template #icon>
                                <ont-icon name="lucide:square-pen" />
                            </template>
                            编辑
                        </el-button>
                        <el-button
                            v-if="canManageMenu('delete')"
                            link
                            type="danger"
                            :disabled="busy || failed"
                            @click="pendingDelete = row">
                            <template #icon>
                                <ont-icon name="lucide:trash" />
                            </template>
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </menu-column>
        </ont-data-table>
        <template #footer>共 {{ menus.length }} 项菜单</template>
        <template #overlays>
            <ont-confirm-dialog
                v-if="pendingDelete"
                title="删除菜单"
                :message="`确认删除菜单“${pendingDelete.name}”？`"
                confirm-icon="lucide:trash"
                @close="pendingDelete = null"
                @confirm="remove" />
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
import {
    OntIcon,
    OntConfirmDialog,
    OntListPage,
    OntDataTable,
    OntRecordColumns,
    OntRowActions,
    OntStatusTag,
} from '@ontoaxis/ui'
import { ref, computed, onMounted } from 'vue'
import { ElButton, ElTag, ElAlert, ElTableColumn } from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchMenus,
    fetchMenuTypeOptions,
    deleteMenu,
    type Menu,
    type MenuTypeOption,
} from './api'
import MenuEditor from './edit.vue'
import { groupOrderedMenus } from './tree'
import { useMenuCapabilities } from './use-menu-capabilities'

const MenuColumn = ElTableColumn<Menu>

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
    pendingDelete = ref<Menu | null>(null),
    editing = ref<Menu | null>(null)
type MenuNode = Menu & { children: MenuNode[] }
const tree = computed(() => {
    const groups = groupOrderedMenus(menus.value)
    function children(parentId: string | null, seen: Set<string>): MenuNode[] {
        return (groups.get(parentId) ?? [])
            .filter((menu) => !seen.has(menu.id))
            .map((menu) => ({
                ...menu,
                children: children(menu.id, new Set([...seen, menu.id])),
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
async function remove() {
    const menu = pendingDelete.value
    pendingDelete.value = null
    if (!menu || busy.value || failed.value || !canManageMenu('delete')) return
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
