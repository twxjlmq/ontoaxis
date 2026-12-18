<template>
    <el-select
        v-if="picker"
        :model-value="source.selected?.id"
        :aria-label="widget.name"
        placeholder="搜索并选择对象"
        :disabled="source.loading"
        clearable
        remote
        filterable
        :remote-method="search"
        :loading="loading"
        @visible-change="toggle"
        @change="choose">
        <template #label>{{ source.selected?.title }}</template>
        <template #loading><p class="ont-empty">正在查询对象…</p></template>
        <el-option
            v-for="row in rows"
            :key="row.id"
            :label="row.title"
            :value="row.id">
            <span class="ont-option">
                <strong>{{ row.title }}</strong>
                <ont-object-value
                    v-for="field in details"
                    :key="field.code"
                    :property="field"
                    :values="row.properties" />
            </span>
        </el-option>
        <template #empty>
            <el-button
                v-if="error"
                text
                @click="refresh">
                加载失败，点击重试
            </el-button>
            <p
                v-else
                class="ont-empty">
                没有匹配的对象
            </p>
        </template>
        <template
            v-if="total > size"
            #footer>
            <el-pagination
                layout="prev,pager,next"
                :current-page="page"
                :page-size="size"
                :pager-count="5"
                :total="total"
                @current-change="page = $event" />
        </template>
    </el-select>
    <span v-else-if="multiple && !output">请先绑定独立的输出对象集合</span>
    <el-popover
        v-else-if="multiple"
        ref="popover"
        trigger="click"
        width="min(94vw,420px)"
        placement="bottom-start"
        @before-enter="toggle(true)"
        @before-leave="toggle(false)">
        <template #reference>
            <el-button
                class="ont-pick"
                :aria-label="widget.name"
                :disabled="source.loading">
                {{
                    selected.length
                        ? '已选 ' + selected.length + ' 个对象'
                        : '选择对象'
                }}
                <ont-icon name="lucide:chevron-down" />
            </el-button>
        </template>
        <div
            class="ont-list"
            @keydown.esc="popover?.hide()">
            <div class="ont-list-toolbar">
                <el-input
                    v-model="term"
                    clearable
                    maxlength="128"
                    :aria-label="'搜索' + widget.name"
                    placeholder="搜索对象"
                    @clear="search('')"
                    @keydown.enter.prevent="search(term)">
                    <template #append>
                        <el-button
                            aria-label="搜索候选对象"
                            @click="search(term)">
                            <ont-icon name="lucide:search" />
                        </el-button>
                    </template>
                </el-input>
                <span>已选 {{ selected.length }} / 200</span>
                <el-button
                    link
                    :disabled="!selected.length"
                    @click="write([])">
                    清空
                </el-button>
            </div>
            <el-skeleton
                v-if="loading || source.loading"
                animated
                :rows="2" />
            <el-alert
                v-else-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    text
                    @click="refresh">
                    重新加载
                </el-button>
            </el-alert>
            <el-empty
                v-else-if="!rows.length"
                description="暂无匹配的对象"
                :image-size="52" />
            <object-cards
                v-else
                multiple
                :fields="details"
                :rows="rows"
                :selected="selected"
                @choose="check" />
            <div class="ont-list-toolbar">
                <el-pagination
                    v-if="total > size"
                    :current-page="page"
                    :page-size="size"
                    :pager-count="5"
                    :total="total"
                    layout="prev,pager,next"
                    @current-change="page = $event" />
                <el-button
                    type="primary"
                    @click="popover?.hide()">
                    完成
                </el-button>
            </div>
        </div>
    </el-popover>
    <div
        v-else
        class="ont-list">
        <span class="ont-list-toolbar">{{ source.total }} 个对象</span>
        <el-skeleton
            v-if="source.loading"
            animated
            :rows="2" />
        <object-cards
            v-else-if="source.rows.length"
            :fields="details"
            :rows="source.rows"
            :selected="source.selected ? [source.selected.id] : []"
            @choose="choose($event.id)" />
        <el-empty
            v-else
            description="暂无匹配的对象"
            :image-size="52" />
        <el-pagination
            v-if="source.total > size"
            layout="prev,pager,next"
            :current-page="source.query.page"
            :page-size="size"
            :pager-count="5"
            :total="source.total"
            @current-change="source.load({ page: $event })" />
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElPopover,
    ElEmpty,
    ElInput,
    ElOption,
    ElPagination,
    ElSelect,
    ElSkeleton,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import ObjectCards from './object-cards.vue'
import { OntObjectValue } from '@ontoaxis/renderer'
import type { Widget } from '../applications/api'
import { useLoad } from '../applications/use-load'
import type { Instance, Property } from './index'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'

defineOptions({ name: 'WorkshopObjectChoices' })
const { widget, source, fields } = defineProps<{
    widget: Widget
    source: ObjectSet
    fields: Property[]
}>()
const context = useWidgetContext()
const picker = computed(() => widget.kind === 'OBJECT_PICKER')
const multiple = computed(() => widget.kind === 'OBJECT_SELECTOR')
const output = computed(() => {
    const v = context.variables.value.get(widget.selection ?? '')
    if (
        v?.kind === 'OBJECT_SET' &&
        v.id !== widget.source &&
        v.typeId === source.typeId &&
        !v.transform
    )
        return v.id
})
const selected = computed(() =>
    output.value ? context.selection(output.value) : []
)
const details = computed(() =>
    fields.filter((f) => f.code !== source.model?.titleProperty)
)
const size = computed(() => source.query.pageSize)
const page = ref(1)
const popover = ref<InstanceType<typeof ElPopover>>()
let selectionChanged = false
const opened = ref(false)
const term = ref('')
const keyword = ref('')
function search(value: string) {
    keyword.value = value.trim().slice(0, 128)
    page.value = 1
}
function toggle(open: boolean) {
    opened.value = open
    if (picker.value) {
        if (!open) search('')
        return
    }
    if (open) {
        term.value = ''
        search('')
        selectionChanged = false
    } else if (
        multiple.value &&
        selectionChanged &&
        context.mode !== 'design'
    ) {
        context.execute(widget)
    }
}
watch(
    () => source.query,
    () => {
        page.value = 1
    }
)
// 复用第一页并独立翻阅候选项，搜索不修改公共对象集合的筛选、排序或选择。
const remote = computed(
    () => opened.value && (!!keyword.value || page.value !== source.query.page)
)
const { data, loading, error, refresh } = useLoad((signal) => {
    if (!remote.value || source.loading || source.error) return
    const query = source.getQuery()
    if (!query) return
    return context.api.queryObjects(
        source.typeId,
        { ...query, page: page.value, keyword: keyword.value },
        signal
    )
})
const rows = computed(() =>
    remote.value ? (data.value?.items ?? []) : source.rows
)
const total = computed(() =>
    remote.value ? (data.value?.total ?? 0) : source.total
)
function check(row: Instance) {
    if (selected.value.includes(row.id))
        write(selected.value.filter((id) => id !== row.id))
    else if (selected.value.length < 200) write([...selected.value, row.id])
}
function write(ids: string[]) {
    if (!output.value) return
    context.setSelection(output.value, ids)
    selectionChanged = true
}
function choose(id?: string | null) {
    if (source.loading || loading.value) return
    if (!id && picker.value) {
        source.clearSelection()
        if (context.mode !== 'design') context.execute(widget)
        return
    }
    const row = rows.value.find((item) => item.id === id)
    if (!row) return
    source.selectCandidate(row)
    if (context.mode !== 'design') context.execute(widget)
}
</script>
<style scoped>
.ont-option,
.ont-list-toolbar {
    display: flex;
    align-items: center;
    gap: 10px;
}
.ont-option {
    overflow: hidden;
    max-width: min(76vw, 540px);
}
.ont-option > * {
    overflow: hidden;
    text-overflow: ellipsis;
}
.ont-option > strong {
    flex-shrink: 0;
    max-width: 68%;
}
.ont-empty {
    text-align: center;
}
.ont-list-toolbar {
    justify-content: space-between;
    white-space: nowrap;
    flex-wrap: wrap;
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.ont-list-toolbar .el-input {
    flex: 1 1 150px;
}
.ont-list {
    display: grid;
    gap: 10px;
    grid-template-columns: minmax(0, 1fr);
}
.ont-pick {
    width: 100%;
}
</style>
