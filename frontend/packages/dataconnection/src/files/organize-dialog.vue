<template>
    <ont-management-dialog
        :title="title"
        :description="description"
        :busy="saving"
        :save-text="moving ? '移动' : '保存'"
        :save-disabled="!!invalid"
        width="min(94vw,480px)"
        @save="save"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent="save">
            <el-form-item
                v-if="moving"
                label="目标目录"
                required>
                <el-select
                    v-model="target"
                    filterable
                    aria-label="目标目录"
                    placeholder="请选择目标目录">
                    <el-option
                        v-for="option in destinations"
                        :key="option.id"
                        :value="option.id"
                        :label="option.path" />
                </el-select>
            </el-form-item>
            <el-form-item
                v-else
                :label="file ? '文件名' : '目录名'"
                required>
                <el-input
                    v-model="name"
                    :maxlength="file ? 180 : 80"
                    :placeholder="
                        file ? '输入文件名，保留原后缀' : '输入目录名'
                    "
                    autofocus />
            </el-form-item>
            <el-alert
                v-if="error || (invalid && (name || moving))"
                :title="error || invalid"
                :closable="false"
                type="warning"
                show-icon />
        </el-form>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    createFolder,
    updateFolder,
    renameFile,
    moveFiles,
    type Folder,
} from './api'
import {
    type EditAction,
    type directoryTree,
    invalidEntryName,
} from './folders'

const props = defineProps<{
    action: EditAction
    folders: Folder[]
    current: string
    tree: ReturnType<typeof directoryTree>
}>()
const emit = defineEmits<{ close: []; saved: [folderId?: string] }>()
const action = props.action
const title = {
    create: '新建目录',
    renameFolder: '重命名目录',
    moveFolder: '移动目录',
    renameFile: '重命名文件',
    moveFiles: '移动文件',
}[action.type]
const file = action.type === 'renameFile' ? action.file : undefined
const folder = 'folder' in action ? action.folder : undefined
const moving = action.type === 'moveFiles' || action.type === 'moveFolder'
const name = ref(file?.name ?? folder?.name ?? '')
const target = ref(folder?.parentId || 'root')
const saving = ref(false),
    error = ref('')
const description =
    action.type === 'moveFiles'
        ? action.files.length === 1
            ? action.files[0]!.name
            : '已选择 ' + action.files.length + ' 个文件'
        : action.type === 'create'
          ? '上级目录为 ' + props.tree.path(props.current)
          : (folder?.name ?? file?.name)
const destinations = computed(() =>
    [
        { id: 'root', path: '根目录' },
        ...props.folders
            .filter(
                (item) =>
                    !folder ||
                    !props.tree
                        .trail(item.id)
                        .some((node) => node.id === folder.id)
            )
            .map((item) => ({ id: item.id, path: props.tree.path(item.id) })),
    ].sort((a, b) => a.path.localeCompare(b.path, 'zh-CN'))
)
const invalid = computed(() => {
    if (moving) {
        const destination = target.value === 'root' ? '' : target.value
        if (
            (folder && (folder.parentId ?? '') === destination) ||
            (action.type === 'moveFiles' &&
                action.files.every(
                    (item) => (item.folderId ?? '') === destination
                ))
        )
            return '请选择其他目录'
        return ''
    }
    const text = name.value
    if (invalidEntryName(text))
        return '请填写有效名称，不能以点开头或包含路径符号。'
    if (file) {
        const suffix = file.originalName.slice(
            file.originalName.lastIndexOf('.')
        )
        return text.toLowerCase().endsWith(suffix.toLowerCase())
            ? ''
            : '请保留 ' + suffix + ' 后缀'
    }
    if (
        props.folders.some(
            (node) =>
                node.id !== folder?.id &&
                (node.parentId ?? '') ===
                    (folder ? (folder.parentId ?? '') : props.current) &&
                node.name === text
        )
    )
        return '当前目录下已有同名目录'
    return ''
})
watch([name, target], () => (error.value = ''))
async function save() {
    if (saving.value || invalid.value) return
    saving.value = true
    error.value = ''
    try {
        const destination = target.value === 'root' ? null : target.value
        if (action.type === 'create') {
            const created = await createFolder(
                name.value,
                props.current || null
            )
            emit('saved', created.id)
            return
        }
        if (action.type === 'renameFile')
            await renameFile(action.file, name.value)
        else if (action.type === 'moveFiles')
            await moveFiles(action.files, destination)
        else await updateFolder(action.folder, name.value, destination)
        emit('saved')
    } catch (e) {
        error.value =
            e instanceof HttpError &&
            e.status === 409 &&
            !file &&
            action.type !== 'moveFiles'
                ? '请检查目录是否重名、层级是否超过 8 层或目录数量是否已达 500 个。若目录已变化，请刷新。'
                : failureMessage(e)
    } finally {
        saving.value = false
    }
}
</script>
