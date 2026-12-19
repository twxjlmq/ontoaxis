<template>
    <el-form-item
        required
        label="文档">
        <div class="ont-document-field">
            <el-select
                v-model="target"
                filterable
                remote
                remote-show-suffix
                clearable
                :value-on-clear="''"
                @visible-change="onOpen"
                :disabled="uploading"
                :loading="loading"
                :remote-method="search"
                aria-label="选择文档"
                placeholder="请选择文档，可输入文件名搜索"
                no-data-text="未找到可绑定的文档">
                <el-option
                    v-if="
                        initial?.documentId &&
                        target === initial.documentId &&
                        !query &&
                        !files.some((item) => item.id === initial.documentId)
                    "
                    :value="initial.documentId"
                    :label="initial.address" />
                <el-option
                    v-for="file in files"
                    :key="file.id"
                    :value="file.id"
                    :label="file.name">
                    {{ file.name }} · {{ file.size }} B ·
                    {{ file.id.slice(-6) }}
                </el-option>
                <template
                    v-if="more"
                    #footer>
                    <el-button
                        link
                        type="primary"
                        @click="load(page + 1)">
                        加载更多
                    </el-button>
                </template>
            </el-select>
        </div>
    </el-form-item>
    <el-form-item
        v-if="canUpload"
        label="上传位置">
        <div class="ont-document-field">
            <el-select
                v-model="folderId"
                :loading="foldersLoading"
                clearable
                filterable
                :disabled="uploading"
                :value-on-clear="''"
                aria-label="选择上传目录"
                placeholder="留空使用数据源同名目录"
                no-data-text="暂无自定义目录">
                <el-option
                    v-for="folder in choices"
                    :key="folder.id"
                    :label="folder.path"
                    :value="folder.id" />
            </el-select>
            <input
                ref="input"
                hidden
                type="file"
                accept=".csv,.txt,.md,.pdf"
                aria-label="选择上传文档"
                @change="receive" />
            <el-button
                :loading="uploading"
                :disabled="!canReceive"
                @click="input?.click()">
                上传文档
            </el-button>
        </div>
        <p
            class="ont-field-help"
            v-if="!folderId">
            {{ locationHelp }}
        </p>
        <p
            v-if="folderError"
            class="ont-field-help">
            目录加载失败。
            <el-button
                link
                type="primary"
                @click="loadFolders">
                重试
            </el-button>
        </p>
        <p
            class="ont-field-help"
            v-if="uploaded">
            已上传至「{{ uploaded }}」
        </p>
    </el-form-item>
    <p class="ont-field-help">
        可选择已有的 CSV、TXT、Markdown 或 PDF
        原件。上传位置只影响新文件，取消保存也会保留已上传的文件。
    </p>
    <el-alert
        v-if="error"
        type="error"
        :title="error"
        :closable="false" />
</template>
<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { ElFormItem, ElSelect, ElOption, ElButton, ElAlert } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import { directoryTree, invalidEntryName } from '../files/folders'
import {
    fetchFiles,
    fetchFolders,
    upload,
    type Folder,
    type SourceFile,
} from '../files/api'
import type { Source } from './api'

const { initial, sourceName } = defineProps<{
    initial: Source | null
    sourceName: string
}>()
const emit = defineEmits<{ busy: [value: boolean] }>()
const target = defineModel<string>({ required: true })
const { canOperate } = usePermissions()
const canUpload = computed(() => canOperate('/dataconnection/files', 'create'))
const folderId = ref(''),
    folders = ref<Folder[]>([]),
    foldersLoading = ref(false),
    folderError = ref(false),
    uploaded = ref('')
const choices = computed(() => {
    const tree = directoryTree(folders.value)
    return folders.value
        .map((folder) => ({ id: folder.id, path: tree.path(folder.id) }))
        .sort((a, b) => a.path.localeCompare(b.path, 'zh-CN'))
})
const canReceive = computed(
    () => !!folderId.value || !!initial || !invalidEntryName(sourceName.trim())
)
const locationHelp = computed(() => {
    if (initial)
        return '未选择时复用该数据源的默认目录，首次上传时按数据源名称创建。'
    const name = sourceName.trim()
    if (!name) return '请先填写数据源名称，或选择上传目录。'
    if (invalidEntryName(name))
        return '数据源名称不符合目录命名规则，请选择上传目录或修改名称。'
    return '未选择时自动使用「根目录 / ' + name + '」。'
})
async function loadFolders() {
    if (!canUpload.value || foldersLoading.value) return
    folderError.value = false
    foldersLoading.value = true
    try {
        folders.value = await fetchFolders(lifetime.signal)
    } catch {
        if (!lifetime.signal.aborted) folderError.value = true
    } finally {
        foldersLoading.value = false
    }
}
const input = ref<HTMLInputElement>()
const files = ref<SourceFile[]>([])
const loading = ref(false),
    uploading = ref(false),
    more = ref(false),
    error = ref('')
let request: AbortController | undefined
let page = 1
const query = ref('')
const lifetime = new AbortController()
async function load(next: number) {
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await fetchFiles(
            query.value,
            next,
            '',
            true,
            current.signal
        )
        if (current.signal.aborted) return
        page = next
        more.value = next * 20 < data.total
        const available = data.items.filter(
            (file) => file.state === 'READY' || file.state === 'BOUND'
        )
        files.value = next === 1 ? available : files.value.concat(available)
    } catch (e) {
        if (!current.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!current.signal.aborted) loading.value = false
    }
}
function onOpen(open: boolean) {
    if (open && query.value) search('')
}
function search(term: string) {
    query.value = term
    void load(1)
}
async function receive() {
    const file = input.value?.files?.[0]
    if (!file || uploading.value || !canReceive.value) return
    input.value!.value = ''
    request?.abort()
    loading.value = false
    uploading.value = true
    emit('busy', true)
    error.value = ''
    try {
        const automatic = folderId.value
            ? undefined
            : initial
              ? { sourceId: initial.id }
              : { sourceName: sourceName.trim() }
        uploaded.value = ''
        const saved = await upload(
            file,
            folderId.value,
            lifetime.signal,
            automatic
        )
        if (lifetime.signal.aborted) return
        files.value = [saved, ...files.value]
        query.value = ''
        if (saved.folderId) {
            if (!folders.value.some((folder) => folder.id === saved.folderId))
                await loadFolders()
            uploaded.value =
                choices.value.find((folder) => folder.id === saved.folderId)
                    ?.path ?? ''
        }
        target.value = saved.id
    } catch (e) {
        if (!lifetime.signal.aborted)
            error.value =
                e instanceof HttpError && e.status === 409
                    ? '无法上传，请检查同名目录是否已被其他数据源使用、目录数量或剩余空间。也可以指定已有目录。'
                    : failureMessage(e)
    } finally {
        uploading.value = false
        emit('busy', false)
    }
}
onMounted(() => {
    search('')
    void loadFolders()
})
onBeforeUnmount(() => {
    request?.abort()
    lifetime.abort()
})
</script>
<style scoped>
.ont-document-field {
    display: flex;
    width: 100%;
    gap: 12px;
    align-items: center;
    flex-wrap: wrap;
}
.ont-document-field .el-select {
    flex: 1;
    min-width: 150px;
}
.ont-field-help {
    width: 100%;
    overflow-wrap: anywhere;
    margin: 6px 0 0;
}
</style>
