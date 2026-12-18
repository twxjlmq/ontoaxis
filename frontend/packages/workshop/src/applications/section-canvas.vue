<template>
    <section
        :aria-label="section.name"
        :class="{
            'is-selected': tools.selected === section,
            'is-overlay': isOverlay(section),
        }"
        :style="sectionSize(section)"
        @click.stop="tools.select(section)"
        @dragover.prevent
        @drop.prevent.stop="tools.drop(section)">
        <header>
            <button
                type="button"
                class="ont-title"
                :title="section.name">
                <ont-icon
                    v-if="isOverlay(section)"
                    :name="
                        section.layout?.mode === 'DRAWER'
                            ? 'lucide:panel-right'
                            : 'lucide:app-window'
                    " />
                <ont-icon
                    v-else-if="section.layout?.collapsible"
                    name="lucide:chevrons-up-down" />
                <span>{{ section.name || '分区' }}</span>
                <ont-icon
                    v-if="section.layout?.visibleWhen"
                    name="lucide:eye"
                    title="已配置条件可见性" />
            </button>
            <template v-if="!tools.readonly">
                <el-button
                    v-if="node.depth < maxDepth"
                    text
                    title="添加子分区"
                    aria-label="添加子分区"
                    :disabled="tools.limit"
                    @click.stop="tools.nest(section)">
                    <ont-icon name="lucide:columns-2" />
                </el-button>
                <el-button
                    text
                    type="primary"
                    aria-label="添加组件"
                    title="添加组件"
                    :disabled="tools.full"
                    @click.stop="tools.choose(section)">
                    <template #icon>
                        <ont-icon name="lucide:plus" />
                    </template>
                    <span>添加组件</span>
                </el-button>
            </template>
        </header>
        <div
            class="ont-grid"
            :style="{ '--columns': section.columns }">
            <slot :section="section" />
            <section-canvas
                v-for="child in node.children"
                :key="child.section.id"
                :node="child"
                :tools="tools">
                <template #default="childSlot">
                    <slot :section="childSlot.section" />
                </template>
            </section-canvas>
        </div>
        <div
            v-if="!section.widgets.length && !node.children.length"
            class="ont-empty">
            <ont-icon name="lucide:panels-top-left" />
            {{ tools.readonly ? '暂无组件' : '添加组件或拖动组件到此处' }}
        </div>
    </section>
</template>
<script lang="ts" setup>
import { computed, type VNode } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import {
    sectionSize,
    isOverlay,
    maxDepth,
    type SectionNode,
} from './section-layout'
import type { Section } from './api'
const { node, tools } = defineProps<{
    node: SectionNode
    tools: {
        readonly: boolean
        limit: boolean
        full: boolean
        selected?: Section
        select: (section: Section) => void
        drop: (section: Section) => void
        nest: (section: Section) => void
        choose: (section: Section) => void
    }
}>()
defineSlots<{ default(props: { section: Section }): VNode[] }>()
const section = computed(() => node.section)
</script>
<style scoped>
section {
    container-type: inline-size;
    padding: 0 12px 12px;
    box-sizing: border-box;
    max-width: 100%;
    min-width: 0;
    align-self: start;
    border: 1px solid var(--line);
    background: var(--surface);
    border-radius: var(--el-border-radius-base);
    overflow: auto;
}
section.is-overlay {
    border-style: dashed;
    border-color: var(--el-border-color-dark);
}
section:hover {
    border-color: var(--el-color-primary-light-5);
}
section.is-selected {
    border-color: var(--accent);
    box-shadow: 0 0 0 1px var(--accent);
}
header {
    display: flex;
    align-items: center;
    gap: 4px;
    min-height: 42px;
}
header .el-button {
    margin: 0;
    padding: 6px;
}
.ont-title {
    display: flex;
    align-items: center;
    gap: 6px;
    min-width: 0;
    flex: 1;
    padding: 0;
    cursor: pointer;
    border: 0;
    background: transparent;
    color: inherit;
    font: inherit;
    font-weight: 600;
}
.ont-title span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.ont-grid {
    display: grid;
    grid-template-columns: repeat(var(--columns), minmax(0, 1fr));
    gap: 12px;
}
.ont-empty {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    flex-direction: column;
    min-height: 115px;
    border: 1px dashed var(--el-border-color);
    color: var(--el-text-color-secondary);
    text-align: center;
}
@container (max-width:800px) {
    .ont-grid {
        grid-template-columns: repeat(min(var(--columns), 2), minmax(0, 1fr));
    }
}
@container (max-width:570px) {
    .ont-grid {
        grid-template-columns: minmax(0, 1fr);
    }
}
@container (max-width:245px) {
    header .el-button span {
        display: none;
    }
}
</style>
