<template>
    <ont-list-page
        title="文件管理"
        :description="description"
        v-model="query"
        search-label="文件名"
        search-placeholder="输入文件名"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #sidebar>
            <folder-panel
                :root="tree.root"
                :current="folderId"
                :expanded="trail.map((node) => node.id)"
                :can-create="canOperate(path, 'create')"
                :can-update="canOperate(path, 'update')"
                :can-delete="canOperate(path, 'delete')"
                :disabled="busy || loading || !!error"
                @open="openFolder"
                @create="edit = { type: 'create' }"
                @edit="edit = $event"
                @delete="askDeleteFolder" />
        </template>
        <template #actions>
            <el-checkbox
                v-model="allFolders"
                :disabled="busy"
                @change="search">
                全部目录
            </el-checkbox>
            <el-button
                :disabled="busy || loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <template v-if="canOperate(path, 'create')">
                <input
                    hidden
                    ref="picker"
                    type="file"
                    accept=".csv,.txt,.md,.pdf"
                    aria-label="选择接入文件"
                    @change="select" />
                <el-button
                    type="primary"
                    :disabled="busy || loading || !quota?.available"
                    :loading="uploading"
                    @click="picker?.click()">
                    <template #icon><ont-icon name="lucide:upload" /></template>
                    {{ uploading ? '上传中' : '上传文件' }}
                </el-button>
            </template>
        </template>
        <el-alert
            v-if="quota && !quota.available"
            type="warning"
            title="文件存储尚未就绪，请联系管理员检查存储目录和配额。"
            :closable="false"
            show-icon />
        <el-alert
            v-if="notice"
            type="error"
            :title="notice"
            show-icon
            @close="notice = ''" />
        <div
            v-if="!error"
            class="files">
            <div class="location">
                <nav
                    class="crumbs"
                    aria-label="当前目录">
                    <template
                        v-for="(node, i) in trail"
                        :key="node.id">
                        <span
                            v-if="i"
                            aria-hidden="true">
                            /
                        </span>
                        <el-button
                            link
                            :type="node.id === folderId ? 'default' : 'primary'"
                            :disabled="busy"
                            @click="openFolder(node)">
                            {{ node.name }}
                        </el-button>
                    </template>
                </nav>
                <el-popover
                    v-if="currentFolder"
                    placement="bottom-start"
                    trigger="click"
                    width="268">
                    <template #reference>
                        <el-button link>目录信息</el-button>
                    </template>
                    <ont-record-details :record="currentFolder" />
                </el-popover>
            </div>
            <div
                v-if="selected.length"
                class="selection">
                <span>已选 {{ selected.length }} 个文件</span>
                <el-button
                    v-if="canOperate(path, 'update')"
                    link
                    type="primary"
                    :disabled="busy || !selected.every(editable)"
                    @click="edit = { type: 'moveFiles', files: selected }">
                    批量移动
                </el-button>
                <el-button
                    v-if="canOperate(path, 'delete')"
                    link
                    type="danger"
                    :disabled="
                        busy ||
                        !quota?.available ||
                        !selected.every((item) => item.removable)
                    "
                    @click="pending = selected">
                    批量删除
                </el-button>
                <span v-if="selected.some((item) => item.state === 'BOUND')">
                    已绑定文件不能删除
                </span>
            </div>
            <ont-data-table
                :data="rows"
                row-key="id"
                @selection-change="onSelection"
                empty-text="暂无符合条件的文件">
                <file-column
                    v-if="
                        canOperate(path, 'update') || canOperate(path, 'delete')
                    "
                    type="selection"
                    width="48"
                    :selectable="selectable" />
                <file-column
                    prop="name"
                    label="文件名"
                    min-width="192">
                    <template #default="{ row }">
                        <div
                            class="file-name"
                            :title="row.name">
                            {{ row.name }}
                        </div>
                        <el-button
                            v-if="allFolders"
                            class="file-path"
                            link
                            type="primary"
                            :title="tree.path(row.folderId)"
                            :disabled="busy"
                            @click="navigate(row.folderId ?? '')">
                            <span class="file-name">
                                {{ tree.path(row.folderId) }}
                            </span>
                        </el-button>
                        <div
                            v-else
                            class="file-info"
                            :title="lastChange(row)">
                            {{ lastChange(row) }}
                        </div>
                    </template>
                </file-column>
                <file-column
                    label="大小"
                    width="101">
                    <template #default="{ row }">
                        {{ size(row.size) }}
                    </template>
                </file-column>
                <file-column
                    label="状态"
                    width="92">
                    <template #default="{ row }">
                        <el-tag
                            disable-transitions
                            :type="
                                row.state === 'BOUND'
                                    ? 'success'
                                    : row.state === 'READY'
                                      ? 'primary'
                                      : 'warning'
                            ">
                            {{ labels[row.state] }}
                        </el-tag>
                    </template>
                </file-column>
                <file-column
                    label="操作"
                    :width="canOperate(path, 'update') ? 260 : 174">
                    <template #default="{ row }">
                        <ont-row-actions>
                            <el-button
                                link
                                type="primary"
                                @click="detail = row">
                                详情
                            </el-button>
                            <el-button
                                v-if="
                                    canOperate(path, 'export') &&
                                    (row.state === 'READY' ||
                                        row.state === 'BOUND')
                                "
                                link
                                type="primary"
                                :disabled="busy || !quota?.available"
                                @click="perform('download', row)">
                                下载
                            </el-button>
                            <template
                                v-if="
                                    canOperate(path, 'update') && editable(row)
                                ">
                                <el-button
                                    link
                                    type="primary"
                                    :disabled="busy"
                                    @click="
                                        edit = {
                                            type: 'renameFile',
                                            file: row,
                                        }
                                    ">
                                    重命名
                                </el-button>
                                <el-button
                                    link
                                    type="primary"
                                    :disabled="busy"
                                    @click="
                                        edit = {
                                            type: 'moveFiles',
                                            files: [row],
                                        }
                                    ">
                                    移动
                                </el-button>
                            </template>
                            <el-button
                                v-if="
                                    canOperate(path, 'delete') && row.removable
                                "
                                link
                                type="danger"
                                :disabled="busy || !quota?.available"
                                @click="pending = [row]">
                                {{
                                    row.state === 'REMOVING'
                                        ? '重试清理'
                                        : '删除'
                                }}
                            </el-button>
                        </ont-row-actions>
                    </template>
                </file-column>
            </ont-data-table>
        </div>
        <template #overlays>
            <organize-dialog
                v-if="edit"
                :action="edit"
                :folders="folders"
                :tree="tree"
                :current="folderId"
                @close="edit = undefined"
                @saved="saved" />
            <ont-confirm-dialog
                v-if="pendingFolder"
                title="删除目录"
                :message="'确认删除空目录“' + pendingFolder.name + '”？'"
                confirm-text="删除"
                confirm-icon="lucide:trash"
                @close="pendingFolder = undefined"
                @confirm="confirmFolder(pendingFolder)" />
            <ont-management-dialog
                v-if="detail"
                title="文件详情"
                width="min(94vw,640px)"
                @close="detail = null">
                <el-descriptions :column="1">
                    <el-descriptions-item label="文件名">
                        {{ detail.name }}
                    </el-descriptions-item>
                    <el-descriptions-item
                        v-if="detail.originalName !== detail.name"
                        label="原始文件名">
                        {{ detail.originalName }}
                    </el-descriptions-item>
                    <el-descriptions-item label="所在目录">
                        {{ tree.path(detail.folderId) }}
                    </el-descriptions-item>
                    <el-descriptions-item label="文件标识">
                        {{ detail.id }}
                    </el-descriptions-item>
                    <el-descriptions-item label="大小">
                        {{ detail.size }} 字节
                    </el-descriptions-item>
                    <el-descriptions-item label="状态">
                        {{ labels[detail.state] }}
                    </el-descriptions-item>
                    <el-descriptions-item label="SHA-256">
                        <code>{{ detail.sha256 || '尚未完成校验' }}</code>
                    </el-descriptions-item>
                </el-descriptions>
                <ont-record-details :record="detail" />
                <template #footer>
                    <el-button @click="detail = null">关闭</el-button>
                </template>
            </ont-management-dialog>
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.length > 1 ? '批量删除' : '删除文件'"
                :message="
                    (pending.length > 1
                        ? '确认删除选中的 ' + pending.length + ' 个文件？'
                        : '确认删除“' + pending[0]!.name + '”？') +
                    '原件删除后无法恢复。'
                "
                confirm-text="删除"
                confirm-icon="lucide:trash"
                @close="pending = null"
                @confirm="perform('delete', pending)" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import {
    ElTableColumn,
    ElCheckbox,
    ElButton,
    ElPopover,
    ElAlert,
    ElDescriptions,
    ElDescriptionsItem,
    ElTag,
} from 'element-plus'
import {
    OntRecordDetails,
    latestRecord,
    OntConfirmDialog,
    OntManagementDialog,
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import FolderPanel from './folder-panel.vue'
import OrganizeDialog from './organize-dialog.vue'
import { directoryTree, type EditAction, type FolderNode } from './folders'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    fetchFiles,
    labels,
    upload,
    download,
    removeFile,
    fetchFolders,
    deleteFiles,
    deleteFolder,
    type Folder,
    type SourceFile,
    type Quota,
} from './api'

const FileColumn = ElTableColumn<SourceFile>
const { canOperate } = usePermissions(),
    path = '/dataconnection/files'
const rows = ref<SourceFile[]>([]),
    quota = ref<Quota>(),
    detail = ref<SourceFile | null>(null),
    pending = ref<SourceFile[] | null>(null)
const edit = ref<EditAction>(),
    pendingFolder = ref<Folder>()
const selected = ref<SourceFile[]>([]),
    folders = ref<Folder[]>([]),
    folderId = ref(''),
    allFolders = ref(false)
const tree = computed(() => directoryTree(folders.value))
const currentFolder = computed(() =>
    folders.value.find((node) => node.id === folderId.value)
)
const trail = computed(() => tree.value.trail(folderId.value))
const query = ref(''),
    total = ref(0),
    page = ref(1),
    notice = ref(''),
    error = ref(''),
    picker = ref<HTMLInputElement>()
const busy = ref(false),
    loading = ref(false),
    uploading = ref(false)
let applied = '',
    request: AbortController | undefined
const lifetime = new AbortController()
const description = computed(() =>
    quota.value?.available
        ? '支持 PDF 和 UTF-8 编码的 CSV、TXT、Markdown 文件，单个文件不超过 ' +
          size(quota.value.limit) +
          '。已用 ' +
          size(quota.value.used) +
          ' / ' +
          size(quota.value.quota) +
          '。'
        : '管理本人上传的文件。'
)
function size(value: number) {
    const scale =
        value >= 1073741824 ? 3 : value >= 1048576 ? 2 : value >= 1024 ? 1 : 0
    return (
        Number((value / 1024 ** scale).toFixed(2)) +
        ' ' +
        ['B', 'KiB', 'MiB', 'GiB'][scale]
    )
}
function lastChange(row: SourceFile) {
    const { name, time } = latestRecord(row)
    return name + ' · ' + time
}

function editable(row: SourceFile) {
    return row.state === 'READY' || row.state === 'BOUND'
}
function selectable(row: SourceFile) {
    return (
        !busy.value &&
        ((canOperate(path, 'update') && editable(row)) ||
            (canOperate(path, 'delete') &&
                row.removable &&
                !!quota.value?.available))
    )
}
function onSelection(selection: SourceFile[]) {
    selected.value = selection
}
function openFolder(node: FolderNode) {
    if (!busy.value) navigate(node.id)
}
function navigate(id: string) {
    folderId.value = id
    allFolders.value = false
    query.value = applied = ''
    notice.value = ''
    void load(1)
}
function saved(created?: string) {
    edit.value = undefined
    notice.value = ''
    if (created) navigate(created)
    else void load(page.value)
}
function askDeleteFolder(folder: Folder) {
    notice.value = ''
    if (
        folders.value.some((node) => node.parentId === folder.id) ||
        (folder.id === folderId.value &&
            !allFolders.value &&
            !applied &&
            total.value > 0) ||
        rows.value.some((row) => row.folderId === folder.id)
    ) {
        notice.value = '请先移走目录中的文件和子目录。'
        return
    }
    pendingFolder.value = folder
}
async function confirmFolder(folder: Folder) {
    if (busy.value) return
    pendingFolder.value = undefined
    busy.value = true
    try {
        await deleteFolder(folder)
        if (folder.id === folderId.value) navigate(folder.parentId ?? '')
        else await load(page.value)
    } catch (e) {
        notice.value =
            e instanceof HttpError && e.status === 409
                ? '无法删除，请先清空目录或刷新后重试。'
                : failureMessage(e)
        await load(page.value)
    } finally {
        busy.value = false
    }
}
function search() {
    applied = query.value
    void load(1)
}
async function load(target: number) {
    if (lifetime.signal.aborted) return
    request?.abort()
    const current = (request = new AbortController())
    selected.value = []
    loading.value = true
    error.value = ''
    try {
        const [data, nodes] = await Promise.all([
            fetchFiles(
                applied,
                target,
                folderId.value,
                allFolders.value,
                current.signal
            ),
            fetchFolders(current.signal),
        ])
        if (current.signal.aborted) return
        folders.value = nodes
        if (folderId.value && !currentFolder.value) {
            navigate('')
            return
        }
        if (target > 1 && (target - 1) * 20 >= data.total) {
            void load(Math.max(1, Math.ceil(data.total / 20)))
            return
        }
        rows.value = data.items
        quota.value = data.quota
        total.value = data.total
        page.value = target
    } catch (e) {
        if (current.signal.aborted) return
        if (e instanceof HttpError && e.status === 404 && folderId.value) {
            navigate('')
            notice.value = '目录已不存在，已返回根目录。'
            return
        }
        error.value = failureMessage(e)
        folders.value = []
        rows.value = []
        quota.value = undefined
    } finally {
        if (current === request) loading.value = false
    }
}
function select() {
    const input = picker.value,
        file = input?.files?.[0],
        usage = quota.value
    if (!input || !file || !usage || busy.value) return
    input.value = ''
    if (!/\.(csv|txt|md|pdf)$/i.test(file.name) || file.name.length > 180)
        notice.value =
            '请选择名称不超过 180 个字符的 CSV、TXT、Markdown 或 PDF 文件。'
    else if (!file.size || file.size > usage.limit)
        notice.value = '文件不能为空，且不能超过 ' + size(usage.limit) + '。'
    else if (file.size > usage.quota - usage.used)
        notice.value = '个人存储空间不足。'
    else void perform('upload', file)
}
async function perform(
    action: 'upload' | 'download' | 'delete',
    item: File | SourceFile | SourceFile[]
) {
    if (busy.value) return
    busy.value = true
    pending.value = null
    uploading.value = action === 'upload'
    notice.value = ''
    try {
        if (item instanceof File) {
            await upload(item, folderId.value, lifetime.signal)
            allFolders.value = false
            applied = query.value = ''
            await load(1)
        } else if (Array.isArray(item)) {
            if (item.length === 1) await removeFile(item[0]!)
            else await deleteFiles(item)
            await load(page.value)
        } else await download(item, lifetime.signal)
    } catch (e) {
        const status = e instanceof HttpError ? e.status : 0
        notice.value =
            status === 422
                ? '文件内容校验失败，请检查 UTF-8 编码、引号及每行列数。'
                : status === 413
                  ? '文件大小超出限制。'
                  : status === 409 && action === 'download'
                    ? '文件缺失或内容校验失败。'
                    : status === 409 && action === 'upload'
                      ? '个人存储空间不足。'
                      : status === 503
                        ? action === 'delete'
                            ? '清理未完成，请刷新后重试待清理的文件。'
                            : '文件存储不可用，请检查存储配置。'
                        : failureMessage(e)
        await load(page.value)
    } finally {
        busy.value = false
        uploading.value = false
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => {
    lifetime.abort()
    request?.abort()
})
</script>
<style scoped>
.file-name,
.file-info {
    display: block;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
.file-path {
    max-width: 100%;
}
.file-info,
.file-path {
    font-size: var(--el-font-size-small);
}
.file-info {
    color: var(--el-text-color-secondary);
}
.location,
.crumbs,
.selection {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
}
.location,
.selection {
    padding: 12px 16px;
    justify-content: space-between;
    flex-wrap: wrap;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.crumbs {
    flex-wrap: wrap;
    color: var(--el-text-color-secondary);
}
.crumbs button {
    max-width: 100%;
    white-space: normal;
    overflow-wrap: anywhere;
    height: auto;
}
.selection {
    justify-content: flex-start;
    gap: 16px;
    background: var(--el-color-primary-light-9);
    font-size: var(--el-font-size-base);
}
.selection button {
    margin: 0;
}
code {
    overflow-wrap: anywhere;
}
</style>
