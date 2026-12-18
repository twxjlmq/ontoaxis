<template>
    <section
        :aria-label="section.name"
        :style="size"
        :class="{ 'is-overlay': overlay, 'is-nested': node.depth > 1 }">
        <h2 v-if="!overlay">
            <button
                v-if="section.layout?.collapsible"
                type="button"
                :aria-expanded="!collapsed"
                @click="state.setActive(section, !collapsed)">
                <ont-icon
                    :name="
                        collapsed
                            ? 'lucide:chevron-right'
                            : 'lucide:chevron-down'
                    " />
                {{ section.name }}
            </button>
            <template v-else>{{ section.name }}</template>
        </h2>
        <div
            v-if="!collapsed"
            class="ont-widgets"
            :style="{ '--columns': section.columns }">
            <article
                v-for="widget in section.widgets"
                :key="widget.id">
                <h3>{{ widget.name }}</h3>
                <workshop-widget :widget="widget" />
            </article>
            <runtime-section
                v-for="child in children"
                :node="child"
                :key="child.section.id" />
            <el-empty
                v-if="!section.widgets.length && !node.children.length"
                description="此分区没有组件"
                :image-size="48" />
        </div>
    </section>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import {
    type SectionNode,
    isOverlay,
    sectionSize,
} from '../applications/section-layout'
import { useWidgetContext } from './use-workshop-state'
import WorkshopWidget from './widget.vue'

const { node } = defineProps<{ node: SectionNode }>()
const state = useWidgetContext()
const section = computed(() => node.section)
const overlay = computed(() => isOverlay(section.value))
const collapsed = computed(
    () => section.value.layout?.collapsible && state.active(section.value)
)
const children = computed(() =>
    node.children.filter((child) => state.visible(child.section))
)
const size = computed(() => {
    const { width, height } = sectionSize(section.value)
    return {
        width: overlay.value ? undefined : width,
        height: collapsed.value ? undefined : height,
    }
})
</script>
<style scoped>
section {
    container-type: inline-size;
    box-sizing: border-box;
    max-width: 100%;
    min-width: 0;
    padding: 14px 18px 6px;
    overflow: auto;
}
.is-overlay {
    padding: 0;
    max-height: calc(100dvh - 135px);
}
.is-nested {
    padding: 12px;
    background: var(--el-fill-color-lighter);
    border-radius: var(--el-border-radius-base);
    border: 1px solid var(--el-border-color-light);
    align-self: start;
}
h2,
h3 {
    margin: 0 0 12px;
    font-size: 15px;
    overflow-wrap: anywhere;
}
h3 {
    font-size: 14px;
}
button {
    display: flex;
    align-items: center;
    gap: 6px;
    color: inherit;
    font: inherit;
    background: none;
    cursor: pointer;
    border: 0;
    padding: 0;
}
button:hover {
    color: var(--el-color-primary);
}
.ont-widgets {
    display: grid;
    grid-template-columns: repeat(var(--columns), minmax(0, 1fr));
    gap: 12px;
}
article {
    min-width: 0;
    overflow: auto;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    padding: 16px;
    overflow-wrap: anywhere;
}
@container (max-width: 1050px) {
    .ont-widgets {
        grid-template-columns: repeat(min(var(--columns), 2), minmax(0, 1fr));
    }
}
@container (max-width: 660px) {
    .ont-widgets {
        grid-template-columns: minmax(0, 1fr);
    }
    section {
        padding-inline: 8px;
    }
}
</style>
