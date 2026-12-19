<template>
    <div class="ont-markdown">
        <div
            v-for="line in lines"
            :key="line.offset"
            :class="['ont-line', line.type]"
            :role="line.level ? 'heading' : undefined"
            :aria-level="line.level">
            <span v-if="line.marker">{{ line.marker }}</span>
            <span>
                <template
                    v-for="part in line.parts"
                    :key="part.offset">
                    <strong v-if="part.tag === 'strong'">
                        {{ part.value }}
                    </strong>
                    <em v-else-if="part.tag === 'em'">{{ part.value }}</em>
                    <code v-else-if="part.tag === 'code'">
                        {{ part.value }}
                    </code>
                    <template v-else>{{ part.value }}</template>
                </template>
            </span>
        </div>
    </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
const { note } = defineProps<{ note: string }>()
// 仅支持有限的行内标记。HTML、链接及其他语法原样作为文本显示。
function inline(line: string) {
    const parts: { offset: number; tag: string; value: string }[] = []
    let from = 0
    for (const match of line.matchAll(
        /`([^`]+)`|\*\*([^*]+)\*\*|\*([^*]+)\*/g
    )) {
        if (match.index > from)
            parts.push({
                offset: from,
                tag: '',
                value: line.slice(from, match.index),
            })
        parts.push({
            offset: match.index,
            tag: match[1] ? 'code' : match[2] ? 'strong' : 'em',
            value: match[1] ?? match[2] ?? match[3],
        })
        from = match.index + match[0].length
    }
    if (from < line.length)
        parts.push({ offset: from, tag: '', value: line.slice(from) })
    return parts
}
const lines = computed(() =>
    note.split(/\r?\n/).map((line, offset) => {
        const prefix = /^(#{1,3}|[-*+]|\d+\.)\s+/.exec(line)
        const marker = prefix?.[1] ?? ''
        const level = marker.startsWith('#') ? marker.length : undefined
        return {
            offset,
            level,
            type: level ? 'ont-title-' + level : '',
            marker: !marker || level ? '' : marker.endsWith('.') ? marker : '•',
            parts: inline(line.slice(prefix?.[0].length ?? 0)),
        }
    })
)
</script>
<style scoped>
.ont-markdown {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    line-height: 1.5;
}
.ont-line {
    display: flex;
    align-items: baseline;
    gap: 6px;
    min-height: 1em;
}
.ont-line span:last-child {
    min-width: 0;
}
.ont-title-1,
.ont-title-2,
.ont-title-3 {
    font-weight: 600;
}
.ont-title-1 {
    font-size: 1.26em;
}
.ont-title-2 {
    font-size: 1.14em;
}
.ont-title-3 {
    font-size: 1.06em;
}
code {
    padding: 1px 4px;
    border-radius: 3px;
    background: var(--el-fill-color);
    font-size: 0.94em;
}
</style>
