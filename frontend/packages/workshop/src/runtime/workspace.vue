<template>
    <div class="ont-workspace">
        <header>
            <nav aria-label="应用页面">
                <button
                    v-for="item in definition.pages"
                    :key="item.id"
                    type="button"
                    :aria-current="page?.id === item.id ? 'page' : undefined"
                    @click="current = item.id">
                    {{ item.name }}
                </button>
            </nav>
            <el-button
                text
                aria-label="刷新应用数据"
                @click="state.refresh">
                <ont-icon name="lucide:refresh-cw" />
            </el-button>
        </header>
        <el-alert
            v-if="preview"
            type="info"
            :closable="false"
            :title="
                unsaved
                    ? '预览模式 · 保存草稿后可以试算函数，预览时无法提交动作'
                    : '预览模式 · 可以查看数据和试算函数，无法提交动作'
            " />

        <el-empty
            v-if="!sections.length"
            description="当前页面没有可见分区" />
        <runtime-section
            v-for="node in sections"
            :key="node.section.id"
            :node="node" />
        <template
            v-for="node in overlays"
            :key="node.section.id">
            <el-drawer
                v-if="node.section.layout?.mode === 'DRAWER'"
                :model-value="state.active(node.section)"
                :title="node.section.name"
                :direction="node.section.layout.side === 'LEFT' ? 'ltr' : 'rtl'"
                :size="overlayWidth(node.section, 460)"
                append-to-body
                destroy-on-close
                :close-on-click-modal="false"
                @close="state.setActive(node.section, false)">
                <runtime-section :node="node" />
            </el-drawer>
            <el-dialog
                v-else
                :model-value="state.active(node.section)"
                :title="node.section.name"
                :width="overlayWidth(node.section, 720)"
                append-to-body
                align-center
                destroy-on-close
                :close-on-click-modal="false"
                @close="state.setActive(node.section, false)">
                <runtime-section :node="node" />
            </el-dialog>
        </template>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElButton, ElEmpty, ElAlert, ElDialog, ElDrawer } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Definition, Section } from '../applications/api'
import RuntimeSection from './runtime-section.vue'
import { sectionTree, isOverlay } from '../applications/section-layout'
import { useWorkshopState } from './use-workshop-state'
defineOptions({ name: 'WorkshopRuntime' })
const {
    definition,
    activePage,
    preview,
    appId,
    release,
    version,
    unsaved = false,
} = defineProps<{
    definition: Definition
    activePage?: string
    preview?: boolean
    appId: string
    release: number
    version: number
    unsaved?: boolean
}>()
const state = useWorkshopState(
    () => definition,
    preview ? 'preview' : 'run',
    () => ({ appId, release, version, unsaved })
)
const current = state.pageId
current.value = activePage
const page = computed(
    () =>
        definition.pages.find((item) => item.id === current.value) ??
        definition.pages[0]
)
const layouts = computed(() =>
    definition.pages.map((p) => ({
        id: p.id,
        roots: sectionTree(p.sections).roots,
    }))
)
const sections = computed(
    () =>
        layouts.value
            .find((layout) => layout.id === page.value?.id)
            ?.roots.filter(
                (node) =>
                    !isOverlay(node.section) && state.visible(node.section)
            ) ?? []
)
// 浮层可以从任意页面触发，不会因切换页面退出。
const overlays = computed(() =>
    layouts.value
        .flatMap((layout) => layout.roots)
        .filter(
            (node) => isOverlay(node.section) && state.visible(node.section)
        )
)
function overlayWidth(section: Section, fallback: number) {
    return 'min(94vw, ' + (section.layout?.width || fallback) + 'px)'
}
</script>
<style scoped>
.ont-workspace {
    color: var(--el-text-color-primary);
    min-width: 0;
    overflow: auto;
    background: var(--el-bg-color-page);
    container-type: inline-size;
}
header,
nav {
    display: flex;
    align-items: center;
}
header {
    position: sticky;
    top: 0;
    z-index: 2;
    justify-content: space-between;
    background: var(--el-bg-color);
    padding: 0 14px;
    border-bottom: 1px solid var(--el-border-color-light);
}
nav {
    overflow: auto;
    gap: 14px;
}
button[aria-current],
nav button:hover {
    color: var(--el-color-primary);
    border-bottom-color: currentColor;
}
nav button {
    padding: 12px 6px;
    font: inherit;
    background: none;
    cursor: pointer;
    color: inherit;
    border: 0;
    border-bottom: 2px solid transparent;
    white-space: nowrap;
}
</style>
