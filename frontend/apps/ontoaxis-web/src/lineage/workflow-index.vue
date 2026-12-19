<template>
    <section
        class="ont-workflow"
        :class="{ wide: wide || playing >= 0 }"
        @pointerdown="menu = undefined">
        <header
            v-if="playing < 0"
            class="ont-top">
            <strong>
                <ont-icon name="lucide:network" />
                工作流血缘
            </strong>
            <el-button
                type="primary"
                :disabled="!graph.size"
                @click="panel = 'search'">
                <ont-icon name="lucide:plus" />
                添加资源
            </el-button>
            <el-button
                text
                :disabled="!visible.size || !viewerKey"
                @click="save">
                <ont-icon name="lucide:save" />
                保存图
            </el-button>
            <el-button
                text
                :disabled="!viewerKey"
                @click="panel = 'frames'">
                <ont-icon name="lucide:presentation" />
                演示画面
            </el-button>
            <workflow-branches
                :workflow="work"
                @updated="refreshAfterUpgrade" />
            <workflow-access
                :workflow="work"
                @colors="accessColors = $event" />
            <div class="ont-fill" />
            <el-button
                v-for="b in actions"
                :key="b.name"
                text
                :disabled="b.disabled"
                :title="b.name"
                :aria-label="b.name"
                @click="b.run()">
                <ont-icon :name="'lucide:' + b.icon" />
            </el-button>
        </header>
        <header
            v-else
            class="ont-top">
            <el-button
                text
                :disabled="playing === 0"
                @click="step(playing - 1)">
                上一帧
            </el-button>
            <strong>
                {{ playing + 1 }} / {{ frames.length }} ·
                {{ frames[playing]?.title }}
            </strong>
            <el-button
                text
                :disabled="playing === frames.length - 1"
                @click="step(playing + 1)">
                下一帧
            </el-button>
            <div class="ont-fill" />
            <el-button @click="exit">退出演示</el-button>
        </header>
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error" />
        <el-alert
            v-else-if="truncated"
            type="warning"
            :closable="false"
            title="返回的血缘图已截断，影响范围与路径可能不完整。" />
        <el-alert
            v-if="!loading && !error && target !== ':' && !graph.has(target)"
            type="info"
            title="该资源未出现在本次可见结果中。" />
        <el-skeleton
            v-if="loading"
            animated />
        <el-empty
            v-else-if="!graph.size && !error"
            description="暂无可见资源" />
        <div
            v-else-if="!error"
            class="ont-content">
            <template v-if="playing < 0">
                <nav>
                    <el-button
                        v-for="b in tabs"
                        :key="b.name"
                        text
                        :type="panel === b.key ? 'primary' : undefined"
                        :bg="panel === b.key"
                        :disabled="b.key === 'frames' && !viewerKey"
                        :aria-label="b.name"
                        :title="b.name"
                        @click="panel = panel === b.key ? '' : b.key">
                        <ont-icon :name="'lucide:' + b.icon" />
                    </el-button>
                </nav>
                <div
                    v-if="panel"
                    class="ont-left">
                    <div class="ont-heading">
                        <strong>
                            {{ tabs.find((t) => t.key === panel)?.name }}
                        </strong>
                        <el-button
                            text
                            aria-label="隐藏侧栏"
                            @click="panel = ''">
                            <ont-icon name="lucide:panel-left-close" />
                        </el-button>
                    </div>
                    <workflow-search
                        v-if="panel === 'search'"
                        :graph="source"
                        :visible="visible"
                        @match="matches = new Set($event)"
                        @add="add"
                        @focus="focus" />
                    <workflow-frames
                        v-else-if="panel === 'frames'"
                        :workflow="work" />
                    <workflow-inspector
                        v-else
                        :graph="graph"
                        :board="board"
                        :vertices="vertices"
                        @add="highlight"
                        @sources="revealSources"
                        @focus="focus"
                        @pin="(keys, pin) => update(keys, { pin })"
                        @edit="addText"
                        @select="select" />
                </div>
            </template>
            <main>
                <div
                    v-if="playing < 0"
                    class="ont-bar">
                    <el-button
                        text
                        :bg="box"
                        :type="box ? 'primary' : undefined"
                        title="框选"
                        aria-label="框选"
                        @click="box = !box">
                        <ont-icon name="lucide:square-dashed-mouse-pointer" />
                    </el-button>
                    <el-button
                        v-if="hasAutomation"
                        text
                        :bg="showTriggers"
                        :aria-pressed="showTriggers"
                        title="显示潜在触发源"
                        aria-label="显示潜在触发源"
                        @click="toggleSources">
                        <ont-icon
                            name="lucide:zap"
                            style="color: #9964db" />
                    </el-button>
                    <el-button
                        text
                        :disabled="!related('up').length"
                        @click="expand('up')">
                        <ont-icon name="lucide:arrow-left" />
                        上游
                    </el-button>
                    <el-button
                        text
                        :disabled="!related('down').length"
                        @click="expand('down')">
                        下游
                        <ont-icon name="lucide:arrow-right" />
                    </el-button>
                    <el-dropdown
                        trigger="click"
                        @command="layout($event)">
                        <el-button text>
                            <ont-icon name="lucide:network" />
                            布局
                            <ont-icon name="lucide:chevron-down" />
                        </el-button>
                        <template #dropdown>
                            <el-dropdown-menu>
                                <el-dropdown-item
                                    v-for="(title, key) in layouts"
                                    :key="key"
                                    :command="key">
                                    {{ title }}
                                </el-dropdown-item>
                            </el-dropdown-menu>
                        </template>
                    </el-dropdown>
                    <el-button
                        text
                        title="文本"
                        aria-label="文本"
                        @click="addText()">
                        <ont-icon name="lucide:type" />
                    </el-button>
                    <el-button
                        text
                        :disabled="!selection.length"
                        aria-label="移出画布"
                        title="仅从画布移出"
                        @click="remove()">
                        <ont-icon name="lucide:circle-minus" />
                    </el-button>
                    <el-dropdown
                        trigger="click"
                        :disabled="!selection.length"
                        @command="paint">
                        <el-button
                            text
                            aria-label="自定义颜色"
                            title="自定义颜色"
                            :disabled="!selection.length">
                            <ont-icon name="lucide:paint-bucket" />
                        </el-button>
                        <template #dropdown>
                            <el-dropdown-menu>
                                <el-dropdown-item
                                    v-for="(name, c) in shadeNames"
                                    :key="c"
                                    :command="c">
                                    {{ name }}
                                </el-dropdown-item>
                                <el-dropdown-item command="clear">
                                    清除颜色
                                </el-dropdown-item>
                            </el-dropdown-menu>
                        </template>
                    </el-dropdown>
                    <action-conditions
                        :workflow="work"
                        @updated="refreshAfterUpgrade" />
                    <upgrade-functions
                        :resources="resources"
                        :visible-resources="allResources"
                        @updated="refreshAfterUpgrade" />
                    <replace-model
                        :resources="resources"
                        :visible-resources="allResources" />
                    <div class="ont-fill" />
                    <el-button
                        text
                        :disabled="!apps.length"
                        :bg="!!workshop"
                        title="Workshop 分屏 (I)"
                        aria-label="Workshop 分屏"
                        @click="split">
                        <ont-icon name="lucide:panels-top-left" />
                    </el-button>
                    <el-button
                        text
                        aria-label="调整节点宽度"
                        title="调整节点宽度"
                        @click="width">
                        <ont-icon name="lucide:move-horizontal" />
                    </el-button>
                    <el-button
                        text
                        :bg="legend"
                        aria-label="图例"
                        title="图例"
                        @click="legend = !legend">
                        <ont-icon name="lucide:palette" />
                    </el-button>
                </div>
                <div class="ont-board">
                    <lineage-canvas
                        ref="canvas"
                        :graph="canvasGraph"
                        :access-colors="accessColors"
                        :root="selection[0] || ''"
                        :board="display"
                        :selected="active?.key || ''"
                        :selection="selection"
                        :visible="visible"
                        :matches="matches"
                        :filtered="matches.size > 0"
                        :color-by-evals="board.mode === '评估通过率'"
                        :box="box && playing < 0"
                        :playing="playing >= 0"
                        @move="move"
                        @select="click"
                        @context="context"
                        @group="select($event, !!$event.length)"
                        @toggle="toggle"
                        @inspect="inspect"></lineage-canvas>
                    <workflow-legend
                        v-if="legend && playing < 0 && !accessColors"
                        class="ont-legend"
                        :board="display"
                        :allowed="allowed"
                        :loading="usageLoading"
                        :error="usageError"
                        @retry="retry"
                        :graph="graph"
                        @change="
                            (mode) =>
                                change({ ...board, mode }, selection, false)
                        "
                        @select="select($event, true)" />
                    <div
                        v-if="!visible.size"
                        class="ont-blank">
                        <el-button @click="panel = 'search'">
                            从搜索添加资源
                        </el-button>
                    </div>
                </div>
                <footer v-if="playing < 0">
                    <eval-panel
                        v-if="active"
                        :vertex="active"
                        :color-by-evals="board.mode === '评估通过率'"
                        @focus="focus" />
                    <small>
                        已选 {{ selection.length }} · 画布 {{ visible.size }} /
                        {{ limit }} 节点　橙色虚线表示版本差异
                        <span v-if="showTriggers">· 紫色虚线表示潜在触发</span>
                    </small>
                </footer>
            </main>
            <workshop-panel
                v-if="app && playing < 0"
                class="ont-right"
                :graph="graph"
                :item="app"
                :apps="apps"
                :selection="selection"
                @open="workshop = $event"
                @highlight="highlight" />
        </div>
        <workflow-note-editor
            v-if="draft"
            :initial="draft.note"
            @save="saveNote"
            @close="draft = undefined" />
        <div
            v-if="menu && active"
            class="ont-menu"
            :style="{ left: menu.x + 'px', top: menu.y + 'px' }"
            @pointerdown.stop
            @click="menu = undefined">
            <button @click="update(selection, { pin: true })">
                固定到左侧
            </button>
            <button
                v-if="active.resource.kind !== 'TEXT'"
                @click="focus(active.key)">
                聚焦此节点
            </button>
            <button
                v-else
                @click="addText(active)">
                编辑文本
            </button>
            <button @click="expand('up', true, true)">选择全部上游</button>
            <button @click="expand('down', true, true)">选择全部下游</button>
            <button @click="copy">复制节点标识</button>
            <button @click="remove()">移出画布</button>
        </div>
        <el-dialog
            v-model="help"
            append-to-body
            title="工作流血缘快捷键"
            width="min(480px, 95vw)">
            <p
                v-for="item in keys"
                :key="item[0]">
                {{ item[0] }}　{{ item[1] }}
            </p>
        </el-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, watch, nextTick } from 'vue'
import {
    ElButton,
    ElMessage,
    ElAlert,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
    ElEmpty,
    ElSkeleton,
    ElDialog,
} from 'element-plus'
import { useEventListener, useMediaQuery } from '@vueuse/core'
import { OntIcon } from '@ontoaxis/ui'
import LineageCanvas from './lineage-canvas.vue'
import EvalPanel from './eval-panel.vue'
import WorkflowFrames from './workflow-frames.vue'
import WorkflowLegend from './workflow-legend.vue'
import WorkflowSearch from './workflow-search.vue'
import WorkflowInspector from './workflow-inspector.vue'
import ReplaceModel from './replace-model.vue'
import UpgradeFunctions from './upgrade-functions.vue'
import ActionConditions from './action-conditions.vue'
import WorkflowAccess from './workflow-access.vue'
import WorkflowBranches from './workflow-branches.vue'
import WorkflowNoteEditor from './workflow-note-editor.vue'
import { triggerOverlay, triggerSources } from './trigger-sources'
import WorkshopPanel from './workshop-panel.vue'
import { useWorkflowUsage } from './use-workflow-usage'
import { useWorkflow } from './use-workflow'
import {
    layouts,
    arrange,
    limit,
    shadeNames,
    type Point,
    type Shade,
} from './workflow'
import type { Vertex } from './graph'
import { keys, hotkey } from './workflow-keys'
const work = useWorkflow()
const {
    canvas,
    graph,
    source,
    visible,
    board,
    selection,
    vertices,
    active,
    resources,
    panel,
    workshop,
    before,
    after,
    loading,
    error,
    truncated,
    target,
    playing,
    viewerKey,
    shots,
    load,
    change,
    select,
    click,
    add,
    focus,
    toggle,
    remove,
    related,
    expand,
    layout,
    move,
    update,
    text,
    save,
    step,
} = work
const {
    allowed,
    display,
    loading: usageLoading,
    error: usageError,
    retry,
} = useWorkflowUsage(board, source)
const { frames } = shots
const narrow = useMediaQuery('(max-width: 980px)')
const wide = ref(false),
    legend = ref(!narrow.value),
    box = ref(false),
    help = ref(false)
const menu = ref<Point>(),
    matches = ref(new Set<string>())
const tabs = [
    { key: 'search', name: '资源搜索', icon: 'search' },
    { key: 'details', name: '所选资源', icon: 'list-tree' },
    { key: 'frames', name: '已保存画面', icon: 'presentation' },
] as const
const actions = computed(() => [
    {
        name: '撤销',
        icon: 'undo-2',
        disabled: !before.value.length,
        run: () => work.undo(),
    },
    {
        name: '重做',
        icon: 'redo-2',
        disabled: !after.value.length,
        run: () => work.undo(true),
    },
    { name: '刷新', icon: 'refresh-cw', disabled: loading.value, run: load },
    { name: '快捷键', icon: 'keyboard', run: () => (help.value = true) },
    {
        name: wide.value ? '退出全屏' : '全屏',
        icon: wide.value ? 'minimize' : 'maximize',
        run: () => (wide.value = !wide.value),
    },
])
const visibleNodes = computed(() =>
    [...visible.value].flatMap((k) => source.value.get(k) ?? [])
)
const allResources = computed(() => visibleNodes.value.map((v) => v.resource))
const apps = computed(() =>
    visibleNodes.value.filter((v) => v.resource.kind === 'WORKSHOP')
)
const app = computed(() => graph.value.get(workshop.value))
watch([workshop, wide], () => {
    if (playing.value < 0) void nextTick(() => canvas.value?.fit())
})
watch(
    [narrow, loading],
    () => {
        if (narrow.value) {
            panel.value = ''
            legend.value = false
        }
    },
    { immediate: true }
)

function split() {
    workshop.value = workshop.value
        ? ''
        : ((
              vertices.value.find((v) => v.resource.kind === 'WORKSHOP') ??
              apps.value[0]
          )?.key ?? '')
}
function inspect(key: string) {
    if (playing.value >= 0) return
    if (graph.value.get(key)?.resource.kind === 'WORKSHOP') workshop.value = key
    else if (key.startsWith('TEXT:')) void addText(graph.value.get(key))
    else focus(key)
}
const accessColors = shallowRef<Map<string, string>>()
watch(playing, (n) => {
    if (n >= 0) accessColors.value = undefined
})
const showTriggers = ref(false)
const hasAutomation = computed(() =>
    allResources.value.some((r) => r.kind === 'AUTOMATION')
)
watch(hasAutomation, (visible) => {
    if (!visible) showTriggers.value = false
})
const canvasGraph = computed(() =>
    showTriggers.value && playing.value < 0
        ? triggerOverlay(graph.value, visible.value)
        : graph.value
)
function revealSources(ids: string[]) {
    showTriggers.value = true
    if (ids.some((key) => !visible.value.has(key))) {
        const keys = selection.value
        add(ids)
        select(keys)
    }
}
function toggleSources() {
    if (showTriggers.value) {
        showTriggers.value = false
        return
    }
    revealSources(
        vertices.value.flatMap((v) =>
            triggerSources(graph.value, v).map((s) => s.action.key)
        )
    )
}
async function refreshAfterUpgrade() {
    const current = viewerKey.value
    const view = board.value
    const keys = selection.value
    await load()
    if (
        !current ||
        current !== viewerKey.value ||
        !view.entries.every((e) => e.note || source.value.has(e.key))
    )
        return
    change(view, keys)
}
function highlight(ids: string[]) {
    if (ids.some((k) => !visible.value.has(k))) add(ids)
    else void canvas.value?.fit()
    select(ids, true)
}
function width() {
    change(
        arrange(
            graph.value,
            { ...board.value, width: board.value.width === 216 ? 280 : 216 },
            'hierarchy'
        )
    )
}
function paint(c: Shade | 'clear') {
    change(
        {
            ...board.value,
            mode: '自定义颜色',
            entries: board.value.entries.map((row) =>
                selection.value.includes(row.key)
                    ? { ...row, color: c === 'clear' ? undefined : c }
                    : row
            ),
        },
        selection.value,
        false
    )
}
function context(key: string, p: Point) {
    if (playing.value >= 0) return
    if (!selection.value.includes(key)) select([key], true)
    menu.value = {
        x: Math.min(p.x, window.innerWidth - 170),
        y: Math.min(p.y, window.innerHeight - 240),
    }
}
const draft = ref<{ key?: string; note: string }>()
function addText(v?: Vertex) {
    draft.value = { key: v?.key, note: v?.resource.name ?? '' }
}
function saveNote(note: string) {
    if (draft.value?.key) update([draft.value.key], { note })
    else text(note)
    draft.value = undefined
}
async function copy() {
    try {
        await navigator.clipboard.writeText(
            selection.value.filter((k) => source.value.has(k)).join('\n')
        )
        ElMessage.success('已复制资源标识')
    } catch {
        ElMessage.warning('无法写入剪贴板')
    }
}
function exit() {
    if (menu.value) menu.value = undefined
    else if (playing.value >= 0) playing.value = -1
    else if (selection.value.length) select([])
    else wide.value = false
}
useEventListener(window, 'keydown', (e) => {
    if (!help.value) hotkey(e, work, split, copy, exit)
})
</script>
<style scoped src="./workflow.css"></style>
