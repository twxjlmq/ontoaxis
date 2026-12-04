<template>
    <el-dialog
        :model-value="true"
        :title="menu ? '编辑菜单' : '新增菜单'"
        width="min(94vw, 560px)"
        @close="$emit('close')"
    >
        <el-form
            label-position="top"
            @submit.prevent="save"
        >
            <el-form-item
                label="名称"
                required
                ><el-input
                    v-model="draft.name"
                    maxlength="80"
            /></el-form-item>
            <el-form-item label="类型"
                ><el-select
                    v-model="draft.kind"
                    @change="draft.entryCode = null"
                    ><el-option
                        label="目录"
                        value="DIRECTORY" /><el-option
                        label="页面入口"
                        value="ENTRY" /></el-select
            ></el-form-item>
            <el-form-item label="父目录"
                ><el-select
                    v-model="draft.parentId"
                    clearable
                    placeholder="顶层菜单"
                    @clear="draft.parentId = null"
                    ><el-option
                        v-for="parent in parents"
                        :key="parent.id"
                        :label="parent.name"
                        :value="parent.id" /></el-select
            ></el-form-item>
            <el-form-item
                v-if="draft.kind === 'ENTRY'"
                label="已注册入口"
                required
                ><el-select
                    v-model="draft.entryCode"
                    placeholder="选择可信入口"
                    ><el-option
                        v-for="entry in entries"
                        :key="entry.entryCode"
                        :label="entry.name"
                        :value="entry.entryCode" /></el-select
            ></el-form-item>
            <el-form-item label="图标"
                ><el-select v-model="draft.icon"
                    ><el-option
                        v-for="icon in icons"
                        :key="icon"
                        :label="icon || '无图标'"
                        :value="icon" /></el-select
            ></el-form-item>
            <el-form-item label="排序"
                ><el-input-number
                    v-model="draft.sortOrder"
                    :min="0"
                    :max="100000"
            /></el-form-item>
            <el-form-item label="启用"
                ><el-switch v-model="draft.enabled"
            /></el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <template #footer
            ><el-button
                :disabled="busy"
                @click="$emit('close')"
                >取消</el-button
            ><el-button
                type="primary"
                :loading="busy"
                @click="save"
                >保存菜单</el-button
            ></template
        >
    </el-dialog>
</template>
<script lang="ts" setup>
import { ref, reactive, computed } from 'vue'
import {
    ElDialog,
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
import { failureMessage } from '@ontoaxis/kernel'
import { saveMenu, type Menu, type Entry } from './api/management'
const props = defineProps<{
    menu: Menu | null
    menus: Menu[]
    entries: Entry[]
}>()
const emit = defineEmits<{ close: []; saved: [] }>()
const draft = reactive<components['schemas']['MenuCreate']>({
    parentId: props.menu?.parentId ?? null,
    kind: props.menu?.kind ?? 'DIRECTORY',
    name: props.menu?.name ?? '',
    icon: props.menu?.icon ?? 'Menu',
    sortOrder: props.menu?.sortOrder ?? 0,
    enabled: props.menu?.enabled ?? true,
    entryCode: props.menu?.entryCode ?? null,
})
const icons = [
    'Setting',
    'User',
    'Menu',
    'Folder',
    'Document',
    'HomeFilled',
    'Grid',
    'Tools',
    'DataAnalysis',
]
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
const busy = ref(false),
    error = ref('')
async function save() {
    if (busy.value) return
    if (
        !draft.name.trim() ||
        draft.name.trim().length > 80 ||
        (draft.kind === 'ENTRY' && !draft.entryCode)
    ) {
        error.value = '请填写名称并选择页面入口。'
        return
    }
    busy.value = true
    error.value = ''
    try {
        const body = {
            ...draft,
            name: draft.name.trim(),
            parentId: draft.parentId || null,
            entryCode: draft.kind === 'DIRECTORY' ? null : draft.entryCode,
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
