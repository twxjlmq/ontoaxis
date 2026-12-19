<template>
    <div class="ont-local">
        <input
            ref="input"
            type="file"
            hidden
            accept=".txt,.md,.csv,.json"
            @change="load" />
        <div class="ont-line">
            <el-button
                @click="input?.click()"
                :loading="reading">
                从本地文件选段
            </el-button>
            <small>UTF-8 · TXT、MD、CSV 或 JSON · 最大 1 MiB</small>
        </div>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template v-if="content">
            <strong>{{ filename }}</strong>
            <small>
                仅在浏览器内预览。用鼠标或键盘选中文字后追加到资料，文件不会上传。
            </small>
            <textarea
                ref="preview"
                :value="content"
                readonly
                aria-label="本地文件内容"
                rows="7"
                @select="selected"
                @selectionchange="selected" />
            <div class="ont-line">
                <el-button
                    :disabled="!valid"
                    @click="append">
                    追加选段
                </el-button>
                <el-button @click="preview?.select()">全选</el-button>
                <el-button @click="close">关闭预览</el-button>
                <small>
                    已选 {{ excerpt.length }} 字，可追加 {{ remaining }} 字
                </small>
            </div>
        </template>
    </div>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElAlert } from 'element-plus'
const text = defineModel<string>({ required: true })
const input = ref<HTMLInputElement>()
const preview = ref<HTMLTextAreaElement>()
const content = ref(''),
    excerpt = ref(''),
    filename = ref(''),
    error = ref(''),
    reading = ref(false)
const remaining = computed(() =>
    Math.max(0, 12000 - text.value.length - (text.value ? 1 : 0))
)
const valid = computed(
    () =>
        excerpt.value.trim().length > 0 &&
        excerpt.value.length <= remaining.value
)
function close() {
    content.value = excerpt.value = filename.value = ''
}
async function load() {
    const file = input.value?.files?.[0]
    if (!file || !input.value || reading.value) return
    input.value.value = ''
    close()
    error.value = ''
    if (!/\.(txt|md|csv|json)$/i.test(file.name) || file.size > 1024 * 1024) {
        error.value = '请选择不超过 1 MiB 的 TXT、MD、CSV 或 JSON 文件。'
        return
    }
    reading.value = true
    try {
        const value = new TextDecoder('utf-8', { fatal: true }).decode(
            await file.arrayBuffer()
        )
        if (!value.trim() || value.includes('\0')) {
            error.value = '请选择有内容的纯文本文件。'
            return
        }
        filename.value = file.name
        content.value = value.replace(/\r\n?/g, '\n')
    } catch {
        error.value = '无法读取文件，请检查文件权限及 UTF-8 编码。'
    } finally {
        reading.value = false
    }
}
function selected(event: Event) {
    const target = event.target
    if (target instanceof HTMLTextAreaElement)
        excerpt.value = target.value.slice(
            target.selectionStart,
            target.selectionEnd
        )
}
function append() {
    if (!valid.value) return
    text.value = [text.value, excerpt.value].filter(Boolean).join('\n')
    close()
}
</script>
<style scoped>
.ont-local {
    display: grid;
    gap: 8px;
    margin-bottom: 14px;
    overflow-wrap: anywhere;
}
.ont-line {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
.el-button {
    margin: 0;
}
small {
    color: var(--el-text-color-regular);
}
textarea {
    font: inherit;
    background: var(--el-fill-color-light);
    color: var(--el-text-color-primary);
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    padding: 10px;
    resize: vertical;
    min-width: 0;
}
</style>
