<template>
    <article class="ont-knowledge-body">
        <component
            v-for="line in lines"
            :key="line.key"
            :is="line.tag">
            <template
                v-for="part in line.parts"
                :key="part.key">
                <strong v-if="part.kind === 'strong'">{{ part.text }}</strong>
                <code v-else-if="part.kind === 'code'">{{ part.text }}</code>
                <a
                    v-else-if="part.href"
                    :href="part.href"
                    target="_blank"
                    rel="noopener noreferrer nofollow">
                    {{ part.text }}
                </a>
                <template v-else>{{ part.text }}</template>
            </template>
        </component>
    </article>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
const props = defineProps<{ body: string }>()
// 词条可包含外部材料，原始 HTML 始终按文本渲染，链接只接受 HTTP(S)。
function inline(text: string) {
    return text
        .split(/(\*\*[^*]+\*\*|`[^`]+`|\[[^[\]]+\]\(https?:\/\/[^\s()]+\))/g)
        .map((chunk, key) => {
            if (key % 2 === 1) {
                if (chunk.startsWith('**'))
                    return { key, kind: 'strong', text: chunk.slice(2, -2) }
                if (chunk.startsWith('`'))
                    return { key, kind: 'code', text: chunk.slice(1, -1) }
                const at = chunk.indexOf('](')
                return {
                    key,
                    text: chunk.slice(1, at),
                    href: chunk.slice(at + 2, -1),
                }
            }
            return { key, text: chunk }
        })
}
const lines = computed(() =>
    props.body.split(/\r?\n/).map((line, key) => {
        const marker = line.match(/^(#{1,3}|>|[-*])\s+/)
        const prefix = marker?.[1]
        const tag = !prefix
            ? 'p'
            : prefix === '>'
              ? 'blockquote'
              : prefix.startsWith('#')
                ? 'h' + (prefix.length + 1)
                : 'li'
        return { key, tag, parts: inline(line.slice(marker?.[0].length ?? 0)) }
    })
)
</script>
<style scoped>
.ont-knowledge-body {
    line-height: 1.8;
    overflow-wrap: anywhere;
    white-space: pre-wrap;
}
p,
li,
blockquote {
    margin: 0.25em 0;
}
p:empty {
    height: 0.75em;
}
li {
    list-style: disc inside;
}
blockquote {
    color: var(--el-text-color-secondary);
    border-left: 3px solid var(--el-border-color);
    padding-left: 1em;
}
code {
    background-color: var(--el-fill-color);
    padding: 0.1em 0.3em;
    border-radius: var(--el-border-radius-small);
}
a {
    color: var(--el-color-primary);
}
</style>
