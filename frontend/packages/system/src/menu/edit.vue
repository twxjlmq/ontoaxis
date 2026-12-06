<template>
    <ont-management-dialog
        :title="menu ? '编辑菜单' : '新增菜单'"
        description="配置应用、分组或页面入口，导航可见性仍由用户权限决定。"
        width="min(94vw, 680px)"
        :busy="busy"
        @close="$emit('close')">
        <el-form
            class="ont-dialog-form"
            label-position="top"
            :disabled="busy"
            @submit.prevent="save">
            <div class="ont-form-grid">
                <el-form-item
                    class="ont-form-field"
                    label="名称"
                    required>
                    <el-input
                        v-model="draft.name"
                        aria-label="名称"
                        maxlength="80"
                        placeholder="请输入菜单名称，例如：系统管理" />
                </el-form-item>
                <el-form-item
                    class="ont-form-field"
                    label="类型">
                    <el-select
                        v-model="nodeType"
                        placeholder="请选择菜单类型"
                        class="ont-field-control"
                        @change="changeNodeType">
                        <el-option
                            label="应用"
                            value="APPLICATION" />
                        <el-option
                            label="分组"
                            value="GROUP" />
                        <el-option
                            label="页面"
                            value="PAGE" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="nodeType !== 'APPLICATION'"
                    class="ont-form-field"
                    label="所属应用或分组"
                    required>
                    <el-select
                        v-model="draft.parentId"
                        clearable
                        filterable
                        placeholder="选择所属应用或分组"
                        class="ont-field-control"
                        @clear="draft.parentId = null">
                        <el-option
                            v-for="parent in parents"
                            :key="parent.id"
                            :label="parent.name"
                            :value="parent.id" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="nodeType === 'PAGE'"
                    class="ont-form-field"
                    label="前端页面"
                    required>
                    <el-select
                        v-model="draft.entryCode"
                        filterable
                        placeholder="选择已发布页面"
                        class="ont-field-control">
                        <el-option
                            v-for="entry in entries"
                            :key="entry.entryCode"
                            :label="entry.name"
                            :value="entry.entryCode" />
                    </el-select>
                </el-form-item>
            </div>
            <p class="ont-form-note">
                {{
                    nodeType === 'APPLICATION'
                        ? '应用显示在最左侧应用栏，内部配置分组和页面。'
                        : nodeType === 'GROUP'
                          ? '分组用于组织当前应用内的页面。'
                          : '页面绑定已实现的前端路由，是否可见由权限决定。'
                }}
            </p>
            <el-form-item
                class="ont-form-field"
                label="图标">
                <ont-icon-picker
                    v-model="draft.icon"
                    :disabled="busy" />
                <p class="ont-field-help">
                    点击打开图标库，搜索并预览所需图标。
                </p>
            </el-form-item>
            <div class="ont-form-grid">
                <el-form-item
                    class="ont-form-field"
                    label="排序">
                    <el-input-number
                        v-model="draft.sortOrder"
                        :min="0"
                        :max="100000"
                        placeholder="请输入排序数字"
                        class="ont-field-control" />
                    <p class="ont-field-help">数字越小越靠前。</p>
                </el-form-item>
                <el-form-item
                    class="ont-form-field"
                    label="启用">
                    <el-switch v-model="draft.enabled" />
                    <p class="ont-field-help">
                        停用后，该菜单及其下级不显示在导航中。
                    </p>
                </el-form-item>
            </div>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                @click="save">
                保存菜单
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, reactive, computed } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElInputNumber,
    ElSwitch,
    ElAlert,
    ElButton,
} from 'element-plus'
import type { components } from '@ontoaxis/contract/management'
import { failureMessage } from '@ontoaxis/platform'
import { OntManagementDialog, OntIconPicker } from '@ontoaxis/ui'
import { saveMenu, type Menu, type Entry } from './api'
import { getMenuNodeType, type MenuNodeType } from './node-type'

defineOptions({ name: 'OntMenuEditor' })

const props = defineProps<{
    menu: Menu | null
    menus: Menu[]
    entries: Entry[]
}>()
const emit = defineEmits<{ close: []; saved: [] }>()
const nodeType = ref<MenuNodeType>(
    props.menu ? getMenuNodeType(props.menu) : 'APPLICATION'
)
const draft = reactive<components['schemas']['MenuCreate']>({
    parentId: props.menu?.parentId ?? null,
    kind: props.menu?.kind ?? 'DIRECTORY',
    name: props.menu?.name ?? '',
    icon: props.menu?.icon ?? 'Menu',
    sortOrder: props.menu?.sortOrder ?? 0,
    enabled: props.menu?.enabled ?? true,
    entryCode: props.menu?.entryCode ?? null,
})
const parents = computed(() =>
    props.menus.filter((m) => m.kind === 'DIRECTORY' && !isDescendant(m))
)
function isDescendant(menu: Menu): boolean {
    const seen = new Set<string>()
    let current: Menu | undefined = menu
    while (current) {
        if (current.id === props.menu?.id || seen.has(current.id)) return true
        seen.add(current.id)
        current = props.menus.find((m) => m.id === current?.parentId)
    }
    return false
}
function changeNodeType() {
    draft.entryCode = null
    if (nodeType.value === 'APPLICATION') draft.parentId = null
}
const busy = ref(false),
    error = ref('')
async function save() {
    if (busy.value) return
    if (
        !draft.name.trim() ||
        draft.name.trim().length > 80 ||
        (nodeType.value === 'PAGE' && !draft.entryCode) ||
        (nodeType.value !== 'APPLICATION' && !draft.parentId)
    ) {
        error.value = '请填写名称，选择所属应用或分组及前端页面。'
        return
    }
    busy.value = true
    error.value = ''
    try {
        const body = {
            ...draft,
            name: draft.name.trim(),
            kind:
                nodeType.value === 'PAGE'
                    ? ('ENTRY' as const)
                    : ('DIRECTORY' as const),
            parentId: nodeType.value === 'APPLICATION' ? null : draft.parentId,
            entryCode: nodeType.value === 'PAGE' ? draft.entryCode : null,
        }
        await saveMenu(
            props.menu?.id ?? null,
            props.menu ? { ...body, version: props.menu.version } : body
        )
        emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
