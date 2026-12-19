<template>
    <div class="ont-pdf">
        <el-button
            link
            type="primary"
            @click="open(pages[0])">
            查看 PDF 原件
        </el-button>
        <el-button
            v-for="n in pages.slice(0, 8)"
            :key="n"
            plain
            size="small"
            @click="open(n)">
            第 {{ n }} 页
        </el-button>
        <small v-if="pages.length > 8">共引用 {{ pages.length }} 页</small>
        <ont-management-dialog
            v-if="visible"
            title="PDF 原件"
            :description="'知识依据 · 第 ' + page + ' 页'"
            width="min(96vw, 980px)"
            @close="close">
            <div class="ont-reader">
                <div class="ont-controls">
                    <el-button
                        :disabled="!doc || page <= 1"
                        @click="go(page - 1)">
                        上一页
                    </el-button>
                    <el-input-number
                        aria-label="原件页码"
                        :model-value="page"
                        :min="1"
                        :max="doc?.numPages"
                        :controls="false"
                        :precision="0"
                        :disabled="!doc"
                        @change="go" />
                    <span>/ {{ doc?.numPages ?? '…' }}</span>
                    <el-button
                        :disabled="!doc || page >= doc.numPages"
                        @click="go(page + 1)">
                        下一页
                    </el-button>
                    <div class="ont-zoom">
                        <el-button
                            :disabled="!doc || zoom <= 0.75"
                            aria-label="缩小"
                            @click="zoom -= 0.25">
                            −
                        </el-button>
                        <span>{{ zoom * 100 }}%</span>
                        <el-button
                            :disabled="!doc || zoom >= 2"
                            aria-label="放大"
                            @click="zoom += 0.25">
                            +
                        </el-button>
                    </div>
                </div>
                <div
                    ref="panel"
                    class="ont-page"
                    aria-live="polite">
                    <el-alert
                        v-if="error"
                        type="error"
                        :title="error"
                        :closable="false" />
                    <span v-else-if="loading">正在加载原件…</span>
                    <canvas
                        v-show="!error && !loading"
                        ref="canvas"
                        :aria-label="'原件第 ' + page + ' 页'" />
                </div>
            </div>
            <template #footer>
                <el-button
                    v-if="error"
                    @click="open(page)">
                    重新加载
                </el-button>
                <el-button @click="close">关闭</el-button>
            </template>
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import {
    onBeforeUnmount,
    onMounted,
    ref,
    shallowRef,
    watch,
    nextTick,
} from 'vue'
import { ElButton, ElAlert, ElInputNumber } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { openDocument, type DocumentHandle } from './pdf-document'
const props = defineProps<{ id: string; pages: number[]; initial: number }>()
const page = ref(1),
    zoom = ref(1),
    visible = ref(false),
    loading = ref(false),
    error = ref('')
const doc = shallowRef<DocumentHandle>(),
    panel = ref<HTMLElement>(),
    canvas = ref<HTMLCanvasElement>()
let request: AbortController | undefined
function close() {
    request?.abort()
    doc.value = undefined
    visible.value = false
}
onBeforeUnmount(close)
onMounted(() => {
    if (props.pages.includes(props.initial)) void open(props.initial)
})
function go(n: number | undefined) {
    if (
        n &&
        Number.isInteger(n) &&
        doc.value &&
        n > 0 &&
        n <= doc.value.numPages
    )
        page.value = n
}
async function open(n: number) {
    request?.abort()
    const controller = (request = new AbortController())
    visible.value = true
    loading.value = true
    error.value = ''
    doc.value = undefined
    page.value = n
    zoom.value = 1
    try {
        const pdf = await openDocument(props.id, controller.signal)
        if (controller.signal.aborted) return
        if (n > pdf.numPages) {
            error.value = '该页超出原件范围，请核对词条中的页码。'
            controller.abort()
            return
        }
        doc.value = pdf
    } catch {
        if (!controller.signal.aborted)
            error.value =
                '无法读取原件，请检查文件是否已删除、已加密或下载权限已变更。'
    }
}
watch(
    [doc, page, zoom],
    async ([pdf, n, scale], _, cleanup) => {
        if (!pdf) return
        let cancelled = false,
            cancel: (() => void) | undefined
        cleanup(() => {
            cancelled = true
            cancel?.()
        })
        loading.value = true
        error.value = ''
        try {
            const source = await pdf.getPage(n)
            await nextTick()
            if (cancelled || !canvas.value || !panel.value) return
            const base = source.getViewport({ scale: 1 })
            const width =
                Math.min(900, Math.max(260, panel.value.clientWidth - 32)) *
                scale
            const density = Math.min(2, window.devicePixelRatio || 1)
            const viewport = source.getViewport({
                scale: (width * density) / base.width,
            })
            if (
                !Number.isFinite(viewport.height) ||
                viewport.height <= 0 ||
                viewport.height > 8192 ||
                viewport.width * viewport.height > 14000000
            )
                throw new Error('Page exceeds render budget')
            const target = canvas.value
            target.width = Math.ceil(viewport.width)
            target.height = Math.ceil(viewport.height)
            target.style.width = width + 'px'
            const task = source.render({ canvas: target, viewport })
            cancel = () => task.cancel()
            await task.promise
            if (!cancelled) {
                panel.value?.scrollTo(0, 0)
                source.cleanup()
            }
        } catch {
            if (!cancelled)
                error.value = '页面渲染失败，请核对原件或尝试缩小页面。'
        } finally {
            if (!cancelled) loading.value = false
        }
    },
    { flush: 'post' }
)
</script>
<style scoped>
.ont-pdf,
.ont-zoom,
.ont-controls {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
}
.ont-pdf .el-button + .el-button,
.ont-controls .el-button + .el-button {
    margin: 0;
}
.ont-reader {
    display: flex;
    flex-direction: column;
    gap: 12px;
    height: min(62dvh, 720px);
}
.ont-controls {
    justify-content: center;
}
.ont-controls .el-input-number {
    width: 70px;
}
.ont-page {
    flex: 1;
    overflow: auto;
    background: var(--el-fill-color);
    padding: 12px;
    text-align: center;
    border-radius: 8px;
}
canvas {
    display: block;
    margin: auto;
    background: white;
    box-shadow: var(--el-box-shadow-light);
}
</style>
