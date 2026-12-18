<template>
    <sync-history
        v-if="mode === 'history'"
        :source="source" />
    <el-alert
        v-else-if="!canExecute || !source.enabled"
        type="info"
        :closable="false"
        :title="
            canExecute
                ? '来源已停用，启用后可预览与同步。'
                : '需要“预览与同步来源数据”权限才能查看正文。'
        " />
    <section
        v-else
        class="ont-online-document"
        aria-label="在线文档预览">
        <div class="source-bar">
            <el-radio-group
                v-model="view"
                aria-label="预览内容"
                :disabled="busy === 'sync'"
                @change="load(false)">
                <el-radio-button value="preview">实时预览</el-radio-button>
                <el-radio-button value="snapshot">上次同步</el-radio-button>
            </el-radio-group>
            <div>
                <el-button
                    :disabled="!!busy"
                    @click="versions = true">
                    历史版本
                </el-button>
                <el-button
                    :loading="busy === 'read'"
                    :disabled="!!busy"
                    @click="load(false)">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    刷新
                </el-button>
                <el-button
                    type="primary"
                    :loading="busy === 'sync'"
                    :disabled="!!busy"
                    @click="load(true)">
                    <template #icon>
                        <ont-icon name="lucide:cloud-download" />
                    </template>
                    立即同步
                </el-button>
            </div>
        </div>
        <p class="ont-field-help">
            {{
                view === 'preview'
                    ? '实时读取远端文档，预览不会保存内容。'
                    : '显示当前连接的本地快照。同步失败、改名和修改用途不会清空已有内容。'
            }}
        </p>
        <el-alert
            v-if="error"
            :type="empty ? 'info' : 'error'"
            :title="error"
            :closable="false"
            show-icon />
        <el-card
            v-if="content"
            shadow="never">
            <template #header>
                <div class="source-bar">
                    <div class="ont-document-info">
                        <el-tag>{{ content.contentType }}</el-tag>
                        <span>{{ formatBytes(content.size) }}</span>
                        <span>
                            {{ view === 'preview' ? '读取于' : '同步于' }}
                            {{ sourceDate.format(new Date(content.fetchedAt)) }}
                        </span>
                    </div>
                    <el-tooltip
                        :content="content.sha256"
                        placement="top">
                        <span class="ont-field-help">
                            SHA-256 {{ content.sha256.slice(0, 12) }}…
                        </span>
                    </el-tooltip>
                </div>
            </template>
            <ont-record-details
                v-if="content.audit"
                :record="content" />
            <div
                v-if="content.pdf"
                class="ont-document-pdf">
                <ont-icon name="lucide:file-text" />
                <el-link
                    :href="content.pdf"
                    target="_blank"
                    rel="noopener noreferrer"
                    type="primary">
                    在新窗口预览 PDF
                </el-link>
                <span class="ont-field-help">
                    浏览器不支持 PDF 预览时将下载文档。
                </span>
            </div>
            <template v-else>
                <pre
                    class="ont-document-text"
                    tabindex="0"
                    aria-label="文档原文"
                    >{{ content.text }}</pre>
                <p
                    v-if="content.truncated"
                    class="ont-field-help">
                    预览仅显示前 10 万个字符。
                </p>
            </template>
        </el-card>
        <span
            v-else-if="busy"
            role="status">
            {{ busy === 'sync' ? '正在同步文档…' : '正在读取文档…' }}
        </span>
        <source-versions
            v-if="versions"
            :source="source"
            @close="versions = false"
            @restored="restored" />
    </section>
</template>
<script setup lang="ts">
import { onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import {
    ElRadioButton,
    ElRadioGroup,
    ElAlert,
    ElButton,
    ElCard,
    ElTag,
    ElLink,
    ElTooltip,
    ElMessage,
} from 'element-plus'
import { OntRecordDetails, OntIcon } from '@ontoaxis/ui'
import { HttpError } from '@ontoaxis/web'
import { sourceDate, type Source } from './api'
import {
    decodeDocument,
    documentError,
    formatBytes,
    readDocument,
    syncDocument,
    type PreviewMode,
} from './online-document/api'
import SourceVersions from './versions/index.vue'
import SyncHistory from './online-document/sync-history.vue'

const { source, canExecute, mode } = defineProps<{
    source: Source
    canExecute: boolean
    mode: 'preview' | 'history'
}>()
const versions = ref(false)
function restored() {
    versions.value = false
    view.value = 'snapshot'
    void load(false)
}
const view = ref<PreviewMode>('preview')
const busy = ref<'sync' | 'read' | ''>('')
const content = shallowRef<ReturnType<typeof decodeDocument>>()
const error = ref('')
const empty = ref(false)
let request: AbortController | undefined

function clearContent() {
    if (content.value?.pdf) URL.revokeObjectURL(content.value.pdf)
    content.value = undefined
}

function reset() {
    versions.value = false
    request?.abort()
    clearContent()
    view.value = 'preview'
    busy.value = ''
    error.value = ''
    empty.value = false
}

async function load(sync: boolean) {
    if (
        !source.enabled ||
        !canExecute ||
        mode !== 'preview' ||
        busy.value === 'sync'
    )
        return
    request?.abort()
    const current = (request = new AbortController())
    const { signal } = current
    busy.value = sync ? 'sync' : 'read'
    error.value = ''
    empty.value = false
    try {
        if (sync) {
            const result = await syncDocument(source, signal)
            if (signal.aborted) return
            ElMessage.success(result.message)
            view.value = 'snapshot'
            busy.value = 'read'
        }
        clearContent()
        const response = await readDocument(source, view.value, signal)
        if (!signal.aborted) content.value = decodeDocument(response)
    } catch (e) {
        if (signal.aborted) return
        const action = busy.value === 'sync' ? 'sync' : view.value
        empty.value =
            action === 'snapshot' && e instanceof HttpError && e.status === 404
        if (e instanceof HttpError && [401, 403, 404, 409].includes(e.status))
            clearContent()
        error.value = documentError(e, action, source.authType)
    } finally {
        if (request === current) busy.value = ''
    }
}

watch(
    [
        () => source.id,
        () => source.version,
        () => source.enabled,
        () => canExecute,
        () => mode,
    ],
    () => {
        reset()
        if (mode === 'preview') void load(false)
    },
    { immediate: true }
)
onBeforeUnmount(reset)
</script>
<style scoped>
.ont-online-document {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
}
.ont-online-document p {
    margin: 0;
}
.ont-document-info {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
    color: var(--el-text-color-regular);
    font-size: var(--el-font-size-base);
}
.ont-document-pdf {
    display: grid;
    justify-items: center;
    gap: 16px;
    padding: 44px 0;
}
.ont-document-text {
    margin: 0;
    max-height: 52dvh;
    overflow: auto;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    line-height: 1.75;
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-regular);
}
</style>
