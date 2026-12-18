<template>
    <ont-management-dialog
        title="历史版本"
        :description="
            (endpoint?.name ?? source.name) +
            ' · 每项保留最近 20 个变更版本。改名、修改用途和启停保留历史。仅显示当前连接与提取规则下的内容。'
        "
        width="min(96vw, 960px)"
        :busy="saving"
        @close="emit('close')">
        <div class="ont-versions">
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false"
                show-icon />
            <template v-if="selected">
                <div class="ont-version-bar">
                    <el-button
                        :disabled="saving"
                        @click="back">
                        返回列表
                    </el-button>
                    <span v-if="comparing && current">
                        V{{ selected.number }} 与当前 V{{ current.number }}
                        {{ same(selected) ? '内容相同' : '内容不同' }}
                    </span>
                    <el-button
                        v-if="canRestore(selected)"
                        type="primary"
                        :disabled="!!error || loading || saving"
                        @click="pending = selected">
                        恢复此版本
                    </el-button>
                </div>
                <p
                    v-if="difference"
                    class="ont-field-help">
                    高亮显示首尾相同部分之间的变化范围。
                </p>
                <p
                    v-if="loading"
                    role="status">
                    正在读取版本内容…
                </p>
                <div
                    v-else
                    class="ont-version-panes">
                    <section
                        v-for="panel in displayedPanels"
                        :key="panel.row.id">
                        <h3>
                            V{{ panel.row.number }}
                            {{ panel.row.id === current?.id ? ' · 当前' : '' }}
                        </h3>
                        <p>
                            {{
                                sourceDate.format(new Date(panel.row.createdAt))
                            }}
                            · {{ recordCreator(panel.row) }}
                        </p>
                        <p>
                            {{ panel.row.contentType }} ·
                            {{ formatBytes(panel.row.size) }}
                            <template v-if="endpoint">
                                · {{ panel.row.recordCount }} 条记录
                            </template>
                        </p>
                        <p class="ont-version-hash">
                            SHA-256 {{ panel.row.sha256 }}
                        </p>
                        <el-link
                            v-if="panel.content.pdf"
                            :href="panel.content.pdf"
                            target="_blank"
                            rel="noopener noreferrer"
                            type="primary">
                            在新窗口预览 PDF
                        </el-link>
                        <template v-else>
                            <div
                                class="ont-version-content"
                                role="region"
                                tabindex="0"
                                :aria-label="
                                    '版本 V' + panel.row.number + ' 的内容'
                                ">
                                <span>{{ panel.prefix }}</span>
                                <mark v-if="panel.changed">
                                    {{ panel.changed }}
                                </mark>
                                <span>{{ panel.suffix }}</span>
                            </div>
                            <p
                                v-if="panel.content.truncated"
                                class="ont-field-help">
                                仅显示前 10 万个字符。
                            </p>
                        </template>
                    </section>
                </div>
            </template>
            <template v-else>
                <ont-data-table
                    :data="items"
                    row-key="id"
                    :empty-text="
                        loading ? '正在读取版本…' : '当前连接暂无历史版本'
                    ">
                    <version-column
                        label="版本"
                        min-width="120">
                        <template #default="{ row }">
                            V{{ row.number }}
                            <el-tag
                                v-if="row.id === current?.id"
                                size="small">
                                当前
                            </el-tag>
                            <div
                                v-if="row.restoredFrom"
                                class="ont-field-help">
                                恢复自 V{{ row.restoredFrom }}
                            </div>
                        </template>
                    </version-column>
                    <version-column
                        label="生成时间"
                        min-width="185">
                        <template #default="{ row }">
                            {{ sourceDate.format(new Date(row.createdAt)) }}
                        </template>
                    </version-column>
                    <version-column
                        label="操作人"
                        min-width="102"
                        show-overflow-tooltip>
                        <template #default="{ row }">
                            {{ recordCreator(row) }}
                        </template>
                    </version-column>
                    <version-column
                        label="内容"
                        min-width="146">
                        <template #default="{ row }">
                            {{
                                endpoint
                                    ? row.recordCount + ' 条记录'
                                    : row.contentType
                            }}
                            <div class="ont-field-help">
                                {{ formatBytes(row.size) }}
                            </div>
                        </template>
                    </version-column>
                    <version-column
                        label="操作"
                        width="213">
                        <template #default="{ row }">
                            <ont-row-actions>
                                <el-button
                                    link
                                    type="primary"
                                    :disabled="loading || saving"
                                    @click="show(row, false)">
                                    查看
                                </el-button>
                                <el-button
                                    v-if="current && row.id !== current.id"
                                    link
                                    type="primary"
                                    :disabled="loading || saving"
                                    @click="show(row, true)">
                                    与当前对比
                                </el-button>
                                <el-button
                                    v-if="canRestore(row)"
                                    link
                                    type="primary"
                                    :disabled="loading || saving || !!error"
                                    @click="pending = row">
                                    恢复
                                </el-button>
                            </ont-row-actions>
                        </template>
                    </version-column>
                </ont-data-table>
                <el-pagination
                    v-if="total > versionPageSize"
                    :disabled="loading || saving"
                    :current-page="page"
                    :page-size="versionPageSize"
                    :total="total"
                    layout="total, prev, pager, next"
                    @current-change="load" />
            </template>
        </div>
        <template #footer>
            <el-button
                :disabled="saving || loading"
                @click="load(1)">
                刷新列表
            </el-button>
            <el-button
                :disabled="saving"
                @click="emit('close')">
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="pending"
        title="恢复历史版本"
        :message="
            '确认恢复 V' +
            pending.number +
            ' 的内容？本次操作会创建新的本地版本，不会修改远端数据。后续同步仍会更新当前内容。'
        "
        confirm-text="确认恢复"
        confirm-icon="lucide:history"
        @close="pending = undefined"
        @confirm="restore" />
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount, shallowRef, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElLink,
    ElMessage,
    ElPagination,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    recordCreator,
    OntManagementDialog,
    OntDataTable,
    OntRowActions,
    OntConfirmDialog,
} from '@ontoaxis/ui'
import { sourceDate, type Source } from '../api'
import type { Endpoint } from '../endpoint-api'
import { decodeDocument, formatBytes } from '../online-document/api'
import {
    listVersions,
    readVersion,
    restoreVersion,
    versionError,
    versionPageSize,
    type SourceVersion,
} from './api'

const { source, endpoint } = defineProps<{
    source: Source
    endpoint?: Endpoint
}>()
const emit = defineEmits<{ close: []; restored: [] }>()
const VersionColumn = ElTableColumn<SourceVersion>
const target = computed(() => ({ source, endpoint }))
const items = ref<SourceVersion[]>([])
const current = ref<SourceVersion>()
const selected = ref<SourceVersion>()
const pending = ref<SourceVersion>()
const comparing = ref(false)
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const error = ref('')
type Panel = { row: SourceVersion; content: ReturnType<typeof decodeDocument> }
const panels = shallowRef<Panel[]>([])
// 仅对受限的文本预览做线性比较，避免大 JSON 或单行内容引起二次方开销。
const difference = computed(() => {
    const [left, right] = panels.value
    if (!left || !right || left.content.pdf || right.content.pdf) return
    const a = left.content.text,
        b = right.content.text
    if (a === b) return
    const limit = Math.min(a.length, b.length)
    let start = 0,
        suffix = 0
    while (start < limit && a[start] === b[start]) start++
    if (start > 0 && /[\uD800-\uDBFF]/.test(a.charAt(start - 1))) start--
    while (
        start + suffix < limit &&
        a[a.length - suffix - 1] === b[b.length - suffix - 1]
    )
        suffix++
    if (suffix > 0 && /[\uDC00-\uDFFF]/.test(a.charAt(a.length - suffix)))
        suffix--
    return { start, suffix }
})
const displayedPanels = computed(() =>
    panels.value.map((panel) => {
        const { text } = panel.content
        const start = difference.value?.start ?? text.length
        const end = text.length - (difference.value?.suffix ?? 0)
        return {
            ...panel,
            prefix: text.slice(0, start),
            changed: text.slice(start, end),
            suffix: text.slice(end),
        }
    })
)
let request: AbortController | undefined
function same(row: SourceVersion) {
    return (
        row.sha256 === current.value?.sha256 &&
        row.contentType === current.value?.contentType
    )
}
function canRestore(row: SourceVersion) {
    return current.value && !same(row) && (!endpoint || endpoint.enabled)
}
function clearPanels() {
    for (const panel of panels.value) {
        if (panel.content.pdf) URL.revokeObjectURL(panel.content.pdf)
    }
    panels.value = []
}
function back() {
    request?.abort()
    clearPanels()
    selected.value = undefined
    comparing.value = false
    loading.value = false
}
async function load(next: number) {
    back()
    error.value = ''
    const controller = (request = new AbortController())
    loading.value = true
    items.value = []
    if (next === 1) current.value = undefined
    try {
        const result = await listVersions(target.value, next, controller.signal)
        if (controller.signal.aborted) return
        if (next === 1) current.value = result.items[0]
        page.value = next
        items.value = result.items
        total.value = result.total
    } catch (e) {
        if (!controller.signal.aborted) error.value = versionError(e)
    } finally {
        if (request === controller) loading.value = false
    }
}
async function show(row: SourceVersion, compare: boolean) {
    back()
    error.value = ''
    selected.value = row
    comparing.value = compare
    const controller = (request = new AbortController())
    loading.value = true
    try {
        const rows = compare && current.value ? [row, current.value] : [row]
        const result = await Promise.all(
            rows.map((item) =>
                readVersion(target.value, item, controller.signal)
            )
        )
        if (controller.signal.aborted) return
        for (const [index, item] of rows.entries()) {
            const content = decodeDocument(result[index]!, !!endpoint)
            panels.value = [...panels.value, { row: item, content }]
        }
    } catch (e) {
        if (controller.signal.aborted) return
        clearPanels()
        error.value = versionError(e)
    } finally {
        if (request === controller) loading.value = false
    }
}
async function restore() {
    if (!pending.value || !current.value || saving.value) return
    const row = pending.value
    pending.value = undefined
    saving.value = true
    error.value = ''
    try {
        const saved = await restoreVersion(target.value, row, current.value.id)
        ElMessage.success('已恢复为 V' + saved.number)
        emit('restored')
    } catch (e) {
        back()
        items.value = []
        error.value = versionError(e)
    } finally {
        saving.value = false
    }
}
watch(
    [
        () => source.id,
        () => source.version,
        () => endpoint?.id,
        () => endpoint?.version,
    ],
    () => {
        pending.value = undefined
        void load(1)
    },
    { immediate: true }
)
onBeforeUnmount(back)
</script>
<style scoped>
.ont-versions {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
}
.ont-version-bar {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    justify-content: space-between;
}
.ont-version-panes {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr));
    gap: 16px;
}
.ont-version-panes section {
    min-width: 0;
    border: 1px solid var(--el-border-color-lighter);
    border-radius: var(--el-border-radius-base);
    padding: 16px;
    overflow-wrap: anywhere;
}
.ont-version-panes h3 {
    margin: 0;
    font-size: var(--el-font-size-medium);
}
.ont-version-panes p {
    margin: 8px 0;
}
.ont-version-hash {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
.ont-version-panes mark {
    background: var(--el-color-warning-light-8);
    color: var(--el-text-color-primary);
}
.ont-version-content {
    font-family: monospace;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    overflow: auto;
    max-height: 38dvh;
    margin: 16px 0 0;
    background: var(--el-fill-color-light);
    padding: 12px;
    line-height: 1.65;
}
</style>
