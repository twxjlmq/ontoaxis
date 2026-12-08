<template>
    <ont-management-dialog
        :title="menu ? '编辑菜单' : '新增菜单'"
        description="配置应用、目录、页面路径及页面可用操作。路径不会自动生成页面。"
        width="min(94vw, 800px)"
        :busy="busy"
        @close="$emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-button
            v-if="failed"
            @click="loadOptions">
            重新加载配置目录
        </el-button>
        <el-form
            class="ont-dialog-form"
            label-position="top"
            :disabled="busy || loading || failed || !canSave()"
            @submit.prevent="save">
            <div class="ont-form-grid">
                <el-form-item
                    label="名称"
                    required>
                    <template #label>
                        <ont-form-label
                            label="名称"
                            description="显示在应用栏或应用菜单中的名称，最多80字。" />
                    </template>
                    <el-input
                        v-model="draft.name"
                        aria-label="名称"
                        maxlength="80"
                        placeholder="请输入菜单名称，例如：系统管理" />
                </el-form-item>
                <el-form-item label="类型">
                    <template #label>
                        <ont-form-label
                            label="类型"
                            :description="nodeTypeDescription" />
                    </template>
                    <el-select
                        v-model="nodeType"
                        aria-label="类型"
                        placeholder="请选择菜单类型">
                        <el-option
                            v-for="option in menuTypeOptions"
                            :key="option.value"
                            :label="option.label"
                            :value="option.value" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="nodeType !== 'APPLICATION'"
                    label="所属应用或目录"
                    required>
                    <el-select
                        v-model="draft.parentId"
                        aria-label="所属应用或目录"
                        filterable
                        clearable
                        placeholder="选择所属应用或目录">
                        <el-option
                            v-for="parent in parents"
                            :key="parent.id"
                            :label="parent.name"
                            :value="parent.id" />
                    </el-select>
                </el-form-item>
                <template v-if="nodeType === 'PAGE'">
                    <el-form-item
                        label="页面路径"
                        required>
                        <template #label>
                            <ont-form-label
                                label="页面路径"
                                description="填写已实现的站内绝对路径，例如/system/roles；不存在的路由不会生成页面。" />
                        </template>
                        <el-input
                            v-model="draft.routePath"
                            aria-label="页面路径"
                            placeholder="例如：/system/roles"
                            maxlength="256" />
                    </el-form-item>
                    <el-form-item
                        label="页面访问权限"
                        required>
                        <el-select
                            v-model="draft.accessPermissionCode"
                            aria-label="页面访问权限"
                            filterable
                            placeholder="选择已注册页面访问权限">
                            <el-option
                                v-for="permission in readPermissions"
                                :key="permission.code"
                                :label="`${permission.name}（${permission.code}）`"
                                :value="permission.code" />
                        </el-select>
                    </el-form-item>
                </template>
                <el-form-item label="图标">
                    <template #label>
                        <ont-form-label
                            label="图标"
                            description="从内置图标库选择导航图标。" />
                    </template>
                    <ont-icon-picker
                        v-model="draft.icon"
                        :disabled="busy || loading || failed" />
                </el-form-item>
                <el-form-item label="排序">
                    <template #label>
                        <ont-form-label
                            label="排序"
                            description="数字越小越靠前。" />
                    </template>
                    <el-input-number
                        v-model="draft.sortOrder"
                        aria-label="排序"
                        :min="0"
                        :max="100000" />
                </el-form-item>
                <el-form-item label="启用">
                    <template #label>
                        <ont-form-label
                            label="启用"
                            description="停用后，该菜单及其下级不显示在导航中。" />
                    </template>
                    <el-switch
                        v-model="draft.enabled"
                        aria-label="启用" />
                </el-form-item>
            </div>
            <el-form-item
                v-if="nodeType === 'PAGE'"
                label="页面操作">
                <template #label>
                    <ont-form-label
                        label="页面操作"
                        description="选择操作类型与已注册权限。未绑定、停用或没有对应权限时，页面按钮不会显示。停用目录类型可保留原引用。" />
                </template>
                <operation-editor
                    v-model="draft.operations"
                    :types="types"
                    :permissions="permissions"
                    :original-type-ids="originalTypeIds" />
            </el-form-item>
        </el-form>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :disabled="loading || failed || !canSave()"
                :loading="busy"
                @click="save">
                保存菜单
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElInputNumber,
    ElSwitch,
} from 'element-plus'
import { OntManagementDialog, OntFormLabel, OntIconPicker } from '@ontoaxis/ui'
import type { Menu } from './api'
import OperationEditor from './operation-editor.vue'
import { useMenuEditor } from './use-menu-editor'
defineOptions({ name: 'OntMenuEditor' })
const props = defineProps<{
    menu: Menu | null
    menus: Menu[]
    recovery?: boolean
}>()
const emit = defineEmits<{ close: []; saved: [] }>()
const {
    canSave,
    nodeType,
    nodeTypeDescription,
    menuTypeOptions,
    draft,
    originalTypeIds,
    types,
    permissions,
    loading,
    failed,
    busy,
    error,
    readPermissions,
    parents,
    loadOptions,
    save,
} = useMenuEditor(props, () => emit('saved'))
</script>
