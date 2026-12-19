<template>
    <div class="ont-pdf-import">
        <el-button @click="show">从 PDF 提取正文</el-button>
        <small v-if="linked">已关联原件 · 保留首行标识与页码可定位原文</small>
        <ont-management-dialog
            v-if="visible"
            title="从 PDF 提取正文"
            description="选择文件管理中已有的 PDF 原件。文本提取在当前浏览器内进行。"
            width="min(94vw, 680px)"
            @close="close">
            <div class="ont-panel">
                <el-input
                    v-model="keyword"
                    placeholder="搜索 PDF 文件名"
                    clearable
                    :disabled="reading"
                    @change="search(1)"
                    @keyup.enter="search(1)" />
                <ont-data-table
                    :data="rows"
                    height="208"
                    size="small"
                    highlight-current-row
                    @row-click="select"
                    :empty-text="
                        loading
                            ? '正在查找…'
                            : '未找到 PDF，请先在文件管理中上传原件'
                    ">
                    <column
                        label="原件"
                        min-width="180">
                        <template #default="{ row }">
                            <el-button
                                :disabled="reading"
                                link
                                type="primary"
                                @click.stop="select(row)">
                                {{ row.name }}
                            </el-button>
                        </template>
                    </column>
                    <column
                        label="大小"
                        width="100">
                        <template #default="{ row }">
                            {{ Math.ceil(row.size / 1024) }} KB
                        </template>
                    </column>
                </ont-data-table>
                <el-pagination
                    v-if="total > 20"
                    layout="prev, pager, next"
                    :current-page="page"
                    :total="total"
                    :page-size="20"
                    @current-change="search" />
                <div v-if="doc && file">
                    <strong>{{ file.name }} · 共 {{ doc.numPages }} 页</strong>
                    <div class="ont-range">
                        从
                        <el-input-number
                            v-model="first"
                            aria-label="起始页"
                            :min="1"
                            :max="doc.numPages"
                            :precision="0"
                            :disabled="reading" />
                        到
                        <el-input-number
                            v-model="last"
                            aria-label="结束页"
                            :min="1"
                            :max="doc.numPages"
                            :precision="0"
                            :disabled="reading" />
                    </div>
                </div>
                <small>
                    每次最多 100 页、5 万字。仅支持有文本层的
                    PDF，文件大小不超过 20 MiB。
                </small>
                <el-checkbox
                    v-if="body"
                    v-model="replace">
                    替换当前正文和原件引用
                </el-checkbox>
                <el-alert
                    v-if="error"
                    :title="error"
                    type="error"
                    :closable="false" />
            </div>
            <template #footer>
                <el-button @click="close">取消</el-button>
                <el-button
                    type="primary"
                    :disabled="!ready"
                    :loading="reading"
                    @click="apply">
                    提取并插入
                </el-button>
            </template>
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, ref, shallowRef } from 'vue'
import {
    ElButton,
    ElInput,
    ElAlert,
    ElCheckbox,
    ElInputNumber,
    ElTableColumn,
    ElPagination,
} from 'element-plus'
import { OntDataTable, OntManagementDialog } from '@ontoaxis/ui'
import {
    files,
    original,
    openDocument,
    extract,
    type DocumentHandle,
    type PdfFile,
} from './pdf-document'

const Column = ElTableColumn<PdfFile>
const body = defineModel<string>({ required: true })
const linked = computed(() => original(body.value))
const visible = ref(false),
    loading = ref(false),
    reading = ref(false),
    replace = ref(false)
const keyword = ref(''),
    page = ref(1),
    total = ref(0),
    error = ref('')
const rows = shallowRef<PdfFile[]>([]),
    file = shallowRef<PdfFile>(),
    doc = shallowRef<DocumentHandle>()
const first = ref(1),
    last = ref(1)
const ready = computed(
    () =>
        doc.value &&
        (!body.value || replace.value) &&
        Number.isInteger(first.value) &&
        Number.isInteger(last.value) &&
        first.value > 0 &&
        last.value <= doc.value.numPages &&
        first.value <= last.value &&
        last.value - first.value < 100
)
let query: AbortController | undefined, download: AbortController | undefined
function close() {
    visible.value = false
    query?.abort()
    download?.abort()
    file.value = undefined
    doc.value = undefined
    replace.value = false
    reading.value = loading.value = false
}
onBeforeUnmount(close)
function show() {
    visible.value = true
    keyword.value = ''
    void search(1)
}
async function search(next: number) {
    if (reading.value) return
    query?.abort()
    download?.abort()
    doc.value = undefined
    file.value = undefined
    const controller = (query = new AbortController())
    page.value = next
    loading.value = true
    rows.value = []
    error.value = ''
    try {
        const result = await files(next, keyword.value, controller.signal)
        if (controller.signal.aborted) return
        rows.value = result.items
        total.value = result.total
    } catch {
        if (!controller.signal.aborted)
            error.value = '无法读取文件列表，请检查权限或重试。'
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
async function select(item: PdfFile) {
    if (reading.value) return
    download?.abort()
    const controller = (download = new AbortController())
    file.value = item
    doc.value = undefined
    error.value = ''
    if (item.size > 20 * 1024 * 1024) {
        error.value = '原件超过 20 MiB。'
        return
    }
    reading.value = true
    try {
        const value = await openDocument(item.id, controller.signal)
        if (controller.signal.aborted) return
        doc.value = value
        first.value = 1
        last.value = Math.min(100, value.numPages)
    } catch {
        if (!controller.signal.aborted)
            error.value = '原件不可用，请检查下载权限及文件是否完整、未加密。'
    } finally {
        if (!controller.signal.aborted) reading.value = false
    }
}
async function apply() {
    if (!ready.value || reading.value || !doc.value || !file.value || !download)
        return
    const { signal } = download
    error.value = ''
    reading.value = true
    try {
        const result = await extract(
            doc.value,
            file.value.id,
            first.value,
            last.value,
            signal
        )
        if (!signal.aborted) {
            body.value = result
            close()
        }
    } catch (e) {
        if (!signal.aborted)
            error.value =
                e instanceof RangeError
                    ? '正文超过 5 万字，请缩小页码范围。'
                    : '没有可提取的文本或文件读取失败，请检查原件。'
    } finally {
        if (!signal.aborted) reading.value = false
    }
}
</script>
<style scoped>
.ont-pdf-import,
.ont-range {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin: 12px 0;
}
.ont-panel {
    display: grid;
    gap: 14px;
    min-width: 0;
    overflow-wrap: anywhere;
}
.ont-panel > * {
    min-width: 0;
}
</style>
