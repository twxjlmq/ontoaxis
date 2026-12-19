<template>
    <section class="ont-writing">
        <div
            class="ont-tools"
            role="toolbar"
            aria-label="正文格式">
            <el-button
                v-for="tool in tools"
                :key="tool.name"
                text
                :disabled="preview"
                :title="tool.name"
                :aria-label="tool.name"
                @click="insert(tool)">
                <ont-icon :name="'lucide:' + tool.icon" />
            </el-button>
            <el-button
                text
                :type="preview ? 'primary' : 'default'"
                :aria-pressed="preview"
                @click="preview = !preview">
                <template #icon>
                    <ont-icon
                        :name="preview ? 'lucide:pencil' : 'lucide:eye'" />
                </template>
                {{ preview ? '继续编辑' : '预览' }}
            </el-button>
        </div>
        <article-content
            v-if="preview"
            :body="body || '暂无正文'" />
        <el-input
            v-else
            ref="editor"
            v-model="body"
            type="textarea"
            :maxlength="50000"
            :autosize="{ minRows: 16 }"
            placeholder="在这里编写正文，支持 Markdown 标题、粗体、引用、列表、代码和链接"
            aria-label="正文" />
    </section>
</template>
<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { ElButton, ElInput, type InputInstance } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import ArticleContent from './article-content.vue'
const body = defineModel<string>({ required: true })
const preview = ref(false)
const editor = ref<InputInstance>()
const tools = [
    { name: '标题', icon: 'heading', before: '## ', after: '' },
    { name: '粗体', icon: 'bold', before: '**', after: '**' },
    { name: '列表', icon: 'list', before: '- ', after: '' },
    { name: '引用', icon: 'quote', before: '> ', after: '' },
    { name: '代码', icon: 'code', before: '`', after: '`' },
    { name: '链接', icon: 'link', before: '[', after: '](https://)' },
]
async function insert(tool: (typeof tools)[number]) {
    const field = editor.value?.textarea
    if (!field) return
    const { selectionStart: start, selectionEnd: end } = field
    const text = body.value.slice(start, end) || tool.name
    const left = body.value.slice(0, start)
    const head =
        left +
        (!tool.after && left && !left.endsWith('\n') ? '\n' : '') +
        tool.before
    const next = head + text + tool.after + body.value.slice(end)
    if (next.length > 50000) return
    body.value = next
    await nextTick()
    field.focus()
    field.setSelectionRange(head.length, head.length + text.length)
}
</script>
<style scoped>
.ont-writing {
    width: 100%;
    min-width: 0;
}
.ont-tools {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 4px;
    padding: 4px 0;
    margin-bottom: 12px;
    border-block: 1px solid var(--el-border-color-lighter);
}
.ont-tools .el-button {
    margin: 0;
}
.ont-tools .el-button:last-child {
    margin-left: auto;
}
</style>
