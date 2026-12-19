<template>
    <div class="ont-widget">
        <div
            v-if="widget.kind === 'TEXT'"
            class="ont-text">
            {{ text }}
        </div>
        <el-button
            v-else-if="widget.kind === 'BUTTON'"
            type="primary"
            :disabled="context.mode === 'design' || !widget.events?.length"
            @click="context.execute(widget)">
            {{ widget.name }}
        </el-button>
        <template v-else-if="widget.kind === 'AGENT'">
            <div
                v-if="!widget.refId || !widget.version"
                class="ont-muted">
                请选择已发布的助手
            </div>
            <div
                v-else-if="context.mode === 'design'"
                class="ont-muted">
                AIP Chatbot · V{{ widget.version }} · 预览时可对话
            </div>
            <component
                v-else
                :is="context.api.StudioChat"
                :key="widget.refId + '-' + widget.version"
                :agent-id="widget.refId"
                :origin="context.origin(widget.id)"
                :release="widget.version"
                :variables="agentInputs"
                @set-change="writeAgentSelection"
                @answer="
                    (value: string) =>
                        context.completeFunction(widget, {
                            type: 'STRING',
                            value,
                        })
                "
                @citation="context.api.openCitation" />
        </template>
        <control-widget
            v-else-if="
                [
                    'TEXT_INPUT',
                    'NUMBER_INPUT',
                    'DROPDOWN',
                    'DATE_PICKER',
                    'CHECKBOX',
                    'BUTTON_GROUP',
                ].includes(widget.kind)
            "
            :widget="widget" />
        <el-alert
            v-else-if="source?.error"
            type="error"
            :title="source.error"
            :closable="false">
            <el-button
                link
                @click="source.load()">
                重试
            </el-button>
            <el-button
                v-if="source.query.filters.length"
                link
                @click="source.clear()">
                清除筛选
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="source?.loading && !source.model"
            :rows="2"
            animated />
        <operation-widget
            v-else-if="widget.kind === 'FUNCTION' && !widget.source"
            :widget="widget" />
        <analysis-widget
            v-else-if="widget.kind === 'XY' && widget.analysis?.function"
            :widget="widget"
            :source="source"
            :fields="[]" />
        <div
            v-else-if="!source"
            class="ont-muted">
            请先配置对象集合
        </div>
        <div
            v-else-if="!valid"
            class="ont-muted">
            已绑定的属性不存在或不可见，请检查组件配置。
        </div>
        <object-choices
            v-else-if="
                ['OBJECT_PICKER', 'OBJECT_SELECTOR', 'LIST'].includes(
                    widget.kind
                )
            "
            :widget="widget"
            :source="source"
            :fields="fields" />
        <analysis-widget
            v-else-if="['PIE', 'XY', 'PIVOT'].includes(widget.kind)"
            :widget="widget"
            :source="source"
            :fields="fields" />
        <filter-list
            v-else-if="widget.kind === 'FILTER'"
            :source="source"
            :fields="fields" />
        <ont-object-collection
            v-else-if="widget.kind === 'TABLE'"
            :fields="fields"
            :rows="source.rows"
            :selected="source.selected"
            :page="source.query.page"
            :page-size="source.query.pageSize"
            :total="source.total"
            @select="select"
            @page-change="page"
            @sort-change="sort" />
        <strong
            v-else-if="widget.kind === 'METRIC'"
            class="ont-metric">
            {{ source.loading ? '…' : source.total.toLocaleString('zh-CN') }}
        </strong>
        <template v-else-if="widget.kind === 'CHART'">
            <ont-property-distribution
                v-if="fields[0]"
                :field="fields[0]"
                :rows="source.rows"
                :total="source.total" />
            <span
                v-else
                class="ont-muted">
                请选择分类属性
            </span>
            <el-pagination
                v-if="source.total > source.query.pageSize"
                size="small"
                layout="prev,pager,next"
                :page-size="source.query.pageSize"
                :total="source.total"
                :current-page="source.query.page"
                :pager-count="5"
                @current-change="page" />
        </template>
        <operation-widget
            v-else-if="widget.kind === 'ACTION' || widget.kind === 'FUNCTION'"
            :widget="widget"
            :source="source" />
        <div
            v-else-if="!source.selected"
            class="ont-muted">
            {{ source.loading ? '正在加载…' : '暂无选中对象' }}
        </div>
        <ont-object-properties
            v-else-if="widget.kind === 'DETAIL'"
            :fields="fields"
            :row="source.selected" />
        <template v-else-if="widget.kind === 'GRAPH'">
            <object-graph
                v-if="can('object:link:read')"
                :key="source.selected.id"
                :object-id="source.selected.id" />
            <span
                v-else
                class="ont-muted">
                无关联读取权限
            </span>
        </template>
    </div>
</template>
<script lang="ts" setup>
import type { Instance } from './index'
import { computed } from 'vue'
import { ElAlert, ElButton, ElPagination, ElSkeleton } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import {
    OntObjectCollection,
    OntObjectProperties,
    OntPropertyDistribution,
} from '@ontoaxis/renderer'
import { agentOutputPrefix } from '../applications/events'
import type { Widget } from '../applications/api'
import { useWidgetContext } from './use-workshop-state'
import FilterList from './filter-list.vue'
import ControlWidget from './control-widget.vue'
import ObjectChoices from './object-choices.vue'
import AnalysisWidget from './analysis-widget.vue'
import ObjectGraph from './object-graph.vue'
import OperationWidget from './operation-widget.vue'
defineOptions({ name: 'WorkshopWidget' })
const { widget } = defineProps<{ widget: Widget }>()
const context = useWidgetContext()
const { can } = usePermissions()
const agentInputs = computed(() =>
    Object.fromEntries(
        Object.entries(widget.bindings)
            .filter(([, source]) => source.startsWith('$var.'))
            .map(([key, source]) => [
                key,
                context.values.value[source.slice(5)] ?? '',
            ])
    )
)
function writeAgentSelection(name: string, typeId: string, ids: string[]) {
    const target = widget.bindings[name]
    if (typeof target !== 'string' || !target.startsWith(agentOutputPrefix))
        return
    const variable = context.variables.value.get(
        target.slice(agentOutputPrefix.length)
    )
    if (
        variable?.kind === 'OBJECT_SET' &&
        !variable.transform &&
        variable.typeId.toLowerCase() === typeId.toLowerCase()
    )
        context.setSelection(variable.id, ids)
}
// 变量内容只作为文本展开一次，并限制重复引用造成的结果放大。
const text = computed(() => {
    let result = ''
    let start = 0
    for (const item of widget.text.matchAll(
        /\{\{([A-Za-z][A-Za-z0-9_-]{0,63})\}\}/g
    )) {
        result +=
            widget.text.slice(start, item.index) +
            (context.values.value[item[1]] ?? item[0])
        if (result.length > 16384) return '文本超出显示长度，请减少变量引用'
        start = item.index + item[0].length
    }
    result += widget.text.slice(start)
    return result.length > 16384 ? '文本超出显示长度，请减少变量引用' : result
})
function select(row: Instance) {
    source.value?.select(row)
    if (context.mode !== 'design' && source.value?.selected?.id === row.id)
        context.execute(widget)
}
const source = computed(() =>
    widget.source ? context.source(widget.source) : undefined
)
const fields = computed(() => {
    const available = source.value?.fields ?? []
    if (!widget.fields.length) {
        if (widget.kind === 'CHART') return []
        return available
    }
    const byCode = new Map(available.map((p) => [p.code, p]))
    return widget.fields.flatMap((code) => byCode.get(code) ?? [])
})
const valid = computed(
    () => !widget.fields.length || fields.value.length === widget.fields.length
)
function page(number: number) {
    void source.value?.load({ page: number })
}
function sort(property: string, descending: boolean) {
    void source.value?.load({ page: 1, sort: property, descending })
}
</script>
<style scoped>
.ont-widget {
    min-width: 0;
    color: var(--el-text-color-regular);
    overflow: auto;
}
.ont-text {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
.ont-muted {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    padding-block: 10px;
}
.ont-metric {
    display: block;
    font-size: 30px;
    line-height: 1.3;
    color: var(--el-text-color-primary);
    font-variant-numeric: tabular-nums;
}
.el-pagination {
    margin-top: 12px;
    overflow: auto;
}
</style>
