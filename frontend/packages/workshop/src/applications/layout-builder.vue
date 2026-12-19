<template>
    <div class="ont-builder">
        <nav>
            <el-button
                v-for="item in panels"
                :key="item.key"
                text
                :title="item.title"
                :aria-label="item.title"
                :aria-pressed="panel === item.key"
                :type="panel === item.key ? 'primary' : 'default'"
                :bg="panel === item.key"
                @click="togglePanel(item.key)">
                <ont-icon :name="'lucide:' + item.icon" />
            </el-button>
            <el-button
                text
                aria-label="配置"
                title="配置"
                :bg="config"
                @click="toggleConfig()">
                <ont-icon name="lucide:panel-right" />
            </el-button>
        </nav>
        <aside
            v-if="panel"
            class="ont-left">
            <template v-if="panel === 'layout'">
                <header>
                    <b>布局</b>
                    <el-button
                        v-if="!readonly"
                        text
                        aria-label="添加页面"
                        title="添加页面"
                        :disabled="draft.pages.length >= 20"
                        @click="addPage">
                        <ont-icon name="lucide:plus" />
                    </el-button>
                </header>
                <template
                    v-for="p in draft.pages"
                    :key="p.id">
                    <button
                        type="button"
                        :class="{ 'is-active': p === page && !section }"
                        @click="selectPage(p)">
                        <ont-icon
                            :name="
                                p === page
                                    ? 'lucide:chevron-down'
                                    : 'lucide:chevron-right'
                            " />
                        <ont-icon name="lucide:file" />
                        <span>{{ p.name || '页面' }}</span>
                    </button>
                    <template v-if="p === page">
                        <template
                            v-for="{ section: s, depth } in tree.rows"
                            :key="s.id">
                            <button
                                type="button"
                                :style="{ paddingLeft: depth * 14 + 6 + 'px' }"
                                :title="s.name"
                                class="ont-branch"
                                :class="{
                                    'is-active': s === section && !widget,
                                }"
                                @click="select(s)">
                                <ont-icon
                                    :name="
                                        s.layout?.mode === 'DRAWER'
                                            ? 'lucide:panel-right'
                                            : s.layout?.mode === 'MODAL'
                                              ? 'lucide:app-window'
                                              : 'lucide:columns-2'
                                    " />
                                <span>{{ s.name || '分区' }}</span>
                                <ont-icon
                                    v-if="s.layout?.visibleWhen"
                                    name="lucide:eye"
                                    title="已配置条件可见性" />
                            </button>
                            <button
                                type="button"
                                :style="{ paddingLeft: depth * 14 + 24 + 'px' }"
                                :title="w.name"
                                class="ont-leaf"
                                v-for="w in s.widgets"
                                :key="w.id"
                                :class="{ 'is-active': w === widget }"
                                @click="select(s, w)">
                                <ont-icon :name="'lucide:' + icons[w.kind]" />
                                <span>{{ w.name || kinds[w.kind] }}</span>
                            </button>
                        </template>
                    </template>
                </template>
                <el-button
                    v-if="!readonly && page"
                    :disabled="page.sections.length >= 20"
                    text
                    type="primary"
                    @click="addSection()">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    添加分区
                </el-button>
                <el-button
                    v-if="!readonly && page"
                    text
                    type="primary"
                    :disabled="tools.limit"
                    @click="addSection(undefined, true)">
                    <template #icon>
                        <ont-icon name="lucide:app-window" />
                    </template>
                    添加浮层
                </el-button>
            </template>
            <template v-else-if="panel === 'variables'">
                <header>
                    <b>变量</b>
                    <el-button
                        v-if="!readonly"
                        text
                        aria-label="添加变量"
                        title="添加变量"
                        :disabled="draft.variables.length >= 50"
                        @click="editVariable(undefined, false)">
                        <ont-icon name="lucide:plus" />
                    </el-button>
                </header>
                <el-input
                    v-model="filter"
                    clearable
                    placeholder="搜索变量"
                    aria-label="搜索变量" />
                <p v-if="!filtered.length">暂无匹配的变量</p>
                <button
                    type="button"
                    v-for="v in filtered"
                    :key="v.id"
                    @click="editVariable(v, false)">
                    <ont-icon
                        :name="
                            v.kind === 'OBJECT_SET'
                                ? 'lucide:database'
                                : 'lucide:variable'
                        " />
                    <span>
                        {{ v.name }}
                        <small>
                            {{ variables[v.kind] }} ·
                            {{ references(draft, v).length }} 个引用
                        </small>
                    </span>
                </button>
            </template>
            <template v-else>
                <header><b>模块设置</b></header>
                <el-form
                    label-position="top"
                    :disabled="readonly">
                    <el-form-item label="应用说明">
                        <el-input
                            type="textarea"
                            v-model="draft.description"
                            placeholder="应用用途及使用说明"
                            :rows="4"
                            maxlength="1000" />
                    </el-form-item>
                </el-form>
                <ont-record-details
                    v-if="summary"
                    :record="summary" />
            </template>
        </aside>
        <main v-if="page">
            <header class="ont-pages">
                <el-button
                    v-for="p in draft.pages"
                    :key="p.id"
                    text
                    :bg="p === page"
                    :type="p === page ? 'primary' : 'default'"
                    @click="selectPage(p)">
                    {{ p.name || '页面' }}
                </el-button>
            </header>
            <div class="ont-canvas">
                <section-canvas
                    v-for="node in tree.roots"
                    :key="node.section.id"
                    :node="node"
                    :tools="tools">
                    <template #default="{ section: s }">
                        <article
                            v-for="w in s.widgets"
                            :key="w.id"
                            :class="{
                                'is-selected': widget === w,
                                'is-hovered': hover === w.id,
                            }"
                            @dragover.prevent.stop="hover = w.id"
                            @drop.prevent.stop="drop(s, w)"
                            @click.stop="select(s, w)">
                            <header>
                                <button
                                    v-if="!readonly"
                                    type="button"
                                    draggable="true"
                                    class="ont-grip"
                                    :aria-label="'移动' + w.name"
                                    title="拖动排序或在配置中调整位置"
                                    @dragstart="drag($event, w)"
                                    @dragend="resetDrag">
                                    <ont-icon name="lucide:grip-vertical" />
                                </button>
                                <button
                                    type="button"
                                    class="ont-widget-title">
                                    <span>{{ w.name || kinds[w.kind] }}</span>
                                </button>
                            </header>
                            <runtime-widget :widget="w" />
                        </article>
                    </template>
                </section-canvas>
                <el-button
                    v-if="!readonly"
                    class="ont-add"
                    :disabled="page.sections.length >= 20"
                    @click="addSection()">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    添加分区
                </el-button>
            </div>
        </main>
        <aside
            v-if="config && page"
            class="ont-right">
            <header>
                <b>
                    {{
                        widget
                            ? kinds[widget.kind]
                            : section
                              ? '分区配置'
                              : '页面配置'
                    }}
                </b>
                <el-button
                    text
                    aria-label="关闭配置"
                    @click="config = false">
                    <ont-icon name="lucide:x" />
                </el-button>
            </header>
            <el-form
                label-position="top"
                :disabled="readonly">
                <widget-settings
                    v-if="widget"
                    :key="widget.id"
                    v-model="widget"
                    :definition="draft"
                    @create="editVariable(undefined, true)"
                    @create-selection="createSelection"
                    @add-set="draft.variables.push($event)" />
                <section-settings
                    v-else-if="section"
                    :key="section.id"
                    :model-value="section"
                    @update:model-value="updateSection"
                    :definition="draft"
                    :rows="tree.rows" />
                <el-form-item
                    v-else
                    label="页面名称"
                    required>
                    <el-input
                        v-model="page.name"
                        maxlength="100"
                        placeholder="输入页面名称" />
                </el-form-item>
                <template v-if="!readonly">
                    <el-form-item
                        v-if="widget && section && page.sections.length > 1"
                        label="所在分区">
                        <el-select
                            :model-value="section.id"
                            @change="relocate">
                            <el-option
                                v-for="s in page.sections"
                                :key="s.id"
                                :label="s.name"
                                :value="s.id" />
                        </el-select>
                    </el-form-item>
                    <footer>
                        <el-button
                            :disabled="index <= 0"
                            @click="shift(-1)">
                            前移
                        </el-button>
                        <el-button
                            :disabled="index >= siblings.length - 1"
                            @click="shift(1)">
                            后移
                        </el-button>
                        <el-button
                            v-if="widget"
                            :disabled="isFull"
                            @click="duplicate">
                            复制
                        </el-button>
                        <el-button
                            type="danger"
                            text
                            :disabled="!!deleteWarning"
                            @click="deleting = true">
                            删除
                        </el-button>
                    </footer>
                    <p
                        v-if="deleteWarning"
                        class="ont-blocked">
                        {{ deleteWarning }}
                    </p>
                </template>
            </el-form>
        </aside>
        <widget-picker
            v-if="adding"
            @close="adding = false"
            @select="addWidget" />
        <variable-dialog
            v-if="editing"
            :variable="editing.current"
            :definition="draft"
            :readonly="readonly"
            :binding-kind="
                editing.bind && widget
                    ? (controlType(widget.kind, widget.control?.multiple) ??
                      'OBJECT_SET')
                    : undefined
            "
            @close="editing = undefined"
            @save="saveVariable"
            @remove="removeVariable" />
        <ont-confirm-dialog
            v-if="deleting"
            title="删除布局内容"
            :message="'确认删除“' + target?.name + '”及其内容吗？'"
            confirm-icon="lucide:trash"
            confirm-text="确认删除"
            @close="deleting = false"
            @confirm="remove" />
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, shallowRef } from 'vue'
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElOption,
    ElSelect,
} from 'element-plus'
import { OntConfirmDialog, OntIcon, OntRecordDetails } from '@ontoaxis/ui'
import {
    kinds,
    variables,
    type Page,
    type Widget,
    type Variable,
    type Definition,
    type Section,
    type Summary,
    type LayerFunction,
} from './api'
import {
    icons,
    isReferenced,
    newId,
    newObjectSet,
    newPage,
    newSection,
    newWidget,
    widgets,
    move,
    references,
    setSource,
} from './layout'
import { controlType, usesObjects, widgetOptions } from './widget-library'
import WidgetPicker from './widget-picker.vue'
import WidgetSettings from './widget-settings.vue'
import VariableDialog from './variable-dialog.vue'
import SectionCanvas from './section-canvas.vue'
import SectionSettings from './section-settings.vue'
import { defaultLayout, sectionTree, type SectionNode } from './section-layout'
import RuntimeWidget from '../runtime/widget.vue'
import { useWorkshopState } from '../runtime/use-workshop-state'

const { readonly } = defineProps<{ readonly: boolean; summary?: Summary }>()
const draft = defineModel<Definition>({ required: true })
const pageId = defineModel<string>('pageId', { required: true })
useWorkshopState(() => draft.value, 'design')
const panels = [
    { key: 'layout', title: '布局', icon: 'panels-top-left' },
    { key: 'variables', title: '变量', icon: 'variable' },
    { key: 'settings', title: '模块设置', icon: 'settings' },
]
const panel = ref(narrow() ? '' : 'layout'),
    config = ref(false)
const filter = ref('')
const filtered = computed(() =>
    draft.value.variables.filter((v) =>
        v.name.toLowerCase().includes(filter.value.toLowerCase())
    )
)
const adding = ref(false),
    deleting = ref(false)
const editing = shallowRef<{ current?: Variable; bind: boolean }>()
const selected = ref(''),
    selectedWidget = ref('')
const page = computed(
    () =>
        draft.value.pages.find((p) => p.id === pageId.value) ??
        draft.value.pages[0]
)
const tree = computed(() => sectionTree(page.value?.sections ?? []))
const section = computed(() =>
    page.value?.sections.find((s) => s.id === selected.value)
)
const widget = computed({
    get: () =>
        section.value?.widgets.find((w) => w.id === selectedWidget.value),
    set: (value) => {
        if (value && widget.value) Object.assign(widget.value, value)
    },
})
const target = computed(() => widget.value ?? section.value ?? page.value)
const siblings = computed<(Widget | Section | Page)[]>(() =>
    widget.value
        ? (section.value?.widgets ?? [])
        : section.value
          ? page.value.sections.filter(
                (s) =>
                    (s.layout?.parent || '') ===
                    (section.value?.layout?.parent || '')
            )
          : draft.value.pages
)
const index = computed(() => siblings.value.indexOf(target.value))
const isFull = computed(() => widgets(draft.value).length >= 100)
const tools = computed(() => ({
    readonly,
    full: isFull.value,
    limit: page.value.sections.length >= 20,
    selected: widget.value ? undefined : section.value,
    choose,
    select,
    drop,
    nest: addSection,
}))
function narrow() {
    return window.matchMedia('(max-width: 1120px)').matches
}
function togglePanel(name: string) {
    panel.value = panel.value === name ? '' : name
    if (panel.value && narrow()) config.value = false
}
function toggleConfig(show = !config.value) {
    config.value = show
    if (show && narrow()) panel.value = ''
}
function selectPage(p: Page) {
    pageId.value = p.id
    selected.value = ''
    selectedWidget.value = ''
    toggleConfig(true)
}
function select(s: Section, w?: Widget) {
    selected.value = s.id
    selectedWidget.value = w?.id ?? ''
    toggleConfig(true)
}
function addPage() {
    const p = newPage('页面 ' + (draft.value.pages.length + 1))
    draft.value.pages.push(p)
    selectPage(p)
}
function addSection(parent?: Section, overlay = false) {
    if (tools.value.limit || readonly) return
    const s = newSection(
        (overlay ? '浮层 ' : '分区 ') + (page.value.sections.length + 1)
    )
    if (overlay || parent) {
        s.layout = {
            ...defaultLayout(),
            parent: parent?.id ?? '',
            mode: overlay ? 'DRAWER' : 'INLINE',
        }
        s.columns = 1
    }
    page.value.sections.push(s)
    select(s)
}
function updateSection(next: Section) {
    if (!readonly && section.value?.id === next.id)
        Object.assign(section.value, next)
}
function choose(s: Section) {
    select(s)
    adding.value = true
}
function addWidget(kind: Widget['kind']) {
    adding.value = false
    const s = section.value
    if (!s || isFull.value) return
    const w = newWidget(kind)
    const sets = draft.value.variables.filter((v) => v.kind === 'OBJECT_SET')
    if (usesObjects(kind) && kind !== 'FUNCTION' && sets.length === 1)
        w.source = sets[0].id
    s.widgets.push(w)
    select(s, w)
}
function copyFunction(fn: LayerFunction | undefined) {
    return fn && { ...fn, bindings: { ...fn.bindings } }
}
function duplicate() {
    if (!section.value || !widget.value || isFull.value) return
    const w = widget.value
    const copy = {
        ...w,
        id: newId(),
        fields: [...w.fields],
        bindings: { ...w.bindings },
        events: w.events?.map((event) => ({ ...event })),
        control: w.control
            ? {
                  ...w.control,
                  options: [...w.control.options],
                  dateTime: w.control.dateTime
                      ? { ...w.control.dateTime }
                      : undefined,
              }
            : undefined,
        buttons: w.buttons?.map((button) => ({
            ...button,
            events: button.events.map((step) => ({ ...step })),
        })),
        analysis: w.analysis
            ? {
                  ...w.analysis,
                  function: copyFunction(w.analysis.function),
                  layers: w.analysis.layers?.map((layer) => ({
                      ...layer,
                      function: copyFunction(layer.function),
                      fields: [...layer.fields],
                  })),
                  series: w.analysis.series?.map((item) => ({ ...item })),
              }
            : undefined,
        selection: w.kind === 'OBJECT_SELECTOR' ? '' : undefined,
    }
    section.value.widgets.splice(index.value + 1, 0, copy)
    select(section.value, copy)
}
// 按子树删除，只有保留的组件引用这些目标时才阻止。
const removing = computed(() => {
    const ids = new Set<string>()
    function collect(node: SectionNode) {
        ids.add(node.section.id)
        node.children.forEach(collect)
    }
    if (!widget.value) {
        if (!section.value) tree.value.roots.forEach(collect)
        else {
            const node = tree.value.rows.find(
                (row) => row.section === section.value
            )
            if (node) collect(node)
        }
    }
    return ids
})
const deleteWarning = computed(() => {
    if (widget.value) return ''
    const ids = removing.value
    const targets = [...ids]
    if (!section.value) {
        if (draft.value.pages.length === 1) return '应用至少保留一个页面'
        targets.push(page.value.id)
    }
    return targets.some((id) => isReferenced(draft.value, id, ids))
        ? '请先移除指向此处的事件，再删除布局。'
        : ''
})
function remove() {
    deleting.value = false
    if (readonly || deleteWarning.value) return
    if (widget.value && section.value) {
        section.value.widgets.splice(index.value, 1)
        selectedWidget.value = ''
    } else if (section.value) {
        const ids = removing.value
        page.value.sections = page.value.sections.filter((s) => !ids.has(s.id))
        selectPage(page.value)
    } else {
        draft.value.pages.splice(index.value, 1)
        selectPage(page.value)
    }
}
function shift(delta: number) {
    if (section.value && !widget.value) {
        const other = siblings.value[index.value + delta]
        const sections = page.value.sections
        const i = sections.indexOf(section.value)
        const j = sections.findIndex((s) => s === other)
        if (i >= 0 && j >= 0) {
            const original = sections[i]
            sections[i] = sections[j]
            sections[j] = original
        }
    } else move(siblings.value, target.value, delta)
}
const moving = ref(''),
    hover = ref('')
function drag(e: DragEvent, w: Widget) {
    moving.value = w.id
    e.dataTransfer?.setData('text/plain', w.name)
}
function resetDrag() {
    moving.value = ''
    hover.value = ''
}
function drop(destination: Section, before?: Widget) {
    const source = page.value.sections.find((s) =>
        s.widgets.some((w) => w.id === moving.value)
    )
    const w = source?.widgets.find((w) => w.id === moving.value)
    resetDrag()
    if (readonly || !source || !w || before === w) return
    const i = before
        ? destination.widgets.indexOf(before)
        : destination.widgets.length
    source.widgets.splice(source.widgets.indexOf(w), 1)
    destination.widgets.splice(i, 0, w)
    select(destination, w)
}
function relocate(id: string) {
    const s = page.value.sections.find((item) => item.id === id)
    if (s && widget.value) {
        moving.value = widget.value.id
        drop(s)
    }
}
function createSelection() {
    const w = widget.value
    const vars = draft.value.variables
    const source = vars.find((v) => v.id === w?.source)
    if (!w || !source?.typeId || vars.length >= 50) return
    const variable = newObjectSet(
        vars,
        source.typeId,
        source.name.slice(0, 80) + '（已选）'
    )
    vars.push(variable)
    w.selection = variable.id
}
function editVariable(current: Variable | undefined, bind: boolean) {
    editing.value = { current, bind }
}
function saveVariable(v: Variable) {
    const variables = draft.value.variables
    const i = variables.findIndex((item) => item.id === v.id)
    if (i >= 0) variables.splice(i, 1, v)
    else variables.push(v)
    if (editing.value?.bind && widget.value) {
        const w = widget.value
        const control = w.control ?? widgetOptions(w.kind).control
        if (control?.range && control.variable && !control.endVariable)
            w.control = { ...control, endVariable: v.id }
        else if (control) w.control = { ...control, variable: v.id }
        else setSource(widget.value, v.id)
    }
    editing.value = undefined
}
function removeVariable() {
    const v = editing.value?.current
    if (v && !references(draft.value, v).length)
        draft.value.variables.splice(draft.value.variables.indexOf(v), 1)
    editing.value = undefined
}
</script>
<style scoped src="./layout-builder.css"></style>
