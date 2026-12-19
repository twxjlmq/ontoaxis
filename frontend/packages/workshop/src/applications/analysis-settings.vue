<template>
    <template v-if="xy">
        <div class="ont-series-heading">
            <strong>图层</strong>
            <el-button
                type="primary"
                link
                :disabled="
                    layers.length >= 3 ||
                    (analysis.function
                        ? !analysis.function.refId
                        : !current.fields[0])
                "
                @click="addLayer">
                添加图层
            </el-button>
        </div>
        <el-form-item>
            <div class="ont-layer-picker">
                <el-select
                    aria-label="当前图层"
                    v-model="active">
                    <el-option
                        v-for="(name, index) in names"
                        :key="index"
                        :value="index"
                        :label="name" />
                </el-select>
                <el-button
                    link
                    type="danger"
                    v-if="extra"
                    @click="removeLayer">
                    删除图层
                </el-button>
            </div>
        </el-form-item>
        <el-form-item label="图层名称">
            <el-input
                :model-value="extra ? extra.name : definitionAnalysis.layerName"
                :maxlength="64"
                :placeholder="'图层 ' + (active + 1) + '（仅编辑时可见）'"
                @input="rename" />
        </el-form-item>
        <el-form-item label="数据来源">
            <el-radio-group
                :model-value="analysis.function ? 'FUNCTION' : 'OBJECT_SET'"
                @change="inputChanged">
                <el-radio-button value="OBJECT_SET">对象集合</el-radio-button>
                <el-radio-button value="FUNCTION">函数聚合</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item
            v-if="!analysis.function"
            label="对象集合"
            required>
            <source-picker
                :source="current.source"
                :sets="sets"
                :allow-create="!extra && props.definition.variables.length < 50"
                @change="sourceChanged"
                @create="emit('create')" />
            <el-button
                v-if="otherSource?.error"
                link
                type="primary"
                @click="otherSource.load()">
                重新加载图层来源
            </el-button>
        </el-form-item>
        <function-settings
            v-if="analysis.function"
            :key="active"
            :binding="analysis.function"
            :source="current.source"
            :allow-create="!extra"
            @source="sourceChanged"
            @add-set="emit('addSet', $event)"
            @create="emit('create')"
            @update:binding="Object.assign(analysis.function, $event)"
            :fields="fields"
            :definition="definition"
            aggregation />
    </template>
    <el-form-item
        v-if="widget.kind !== 'PIVOT'"
        label="图表类型">
        <el-radio-group
            size="small"
            :model-value="analysis.display"
            @change="display">
            <el-radio-button
                v-for="item in displays"
                :key="item.value"
                :value="item.value">
                {{ item.label }}
            </el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        v-if="!analysis.function"
        :label="widget.kind === 'PIVOT' ? '行属性' : '分组属性'"
        required>
        <el-select
            :model-value="current.fields[0]"
            :loading="loading"
            :disabled="!current.source"
            filterable
            placeholder="选择分组属性"
            @change="row">
            <el-option
                v-for="field in groupingFields"
                :key="field.code"
                :label="field.name"
                :value="field.code" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="
            widget.kind === 'PIVOT' ||
            (xy && !analysis.function && metrics.length === 1)
        "
        :label="widget.kind === 'PIVOT' ? '列属性' : '分段属性'">
        <el-select
            :model-value="current.fields[1]"
            :loading="loading"
            :disabled="!current.fields.length"
            filterable
            clearable
            :placeholder="
                widget.kind === 'PIVOT'
                    ? '可选，按列交叉统计'
                    : '可选，按属性值拆分系列'
            "
            @change="column">
            <el-option
                v-for="field in fields"
                :key="field.code"
                :label="field.name"
                :value="field.code"
                :disabled="field.code === current.fields[0]" />
        </el-select>
    </el-form-item>
    <template
        v-for="(item, i) in metrics"
        :key="i">
        <div
            v-if="xy && !analysis.function"
            class="ont-series-heading">
            <strong>系列 {{ i + 1 }}</strong>
            <el-button
                v-if="i"
                link
                type="danger"
                :aria-label="'删除系列 ' + (i + 1)"
                @click="remove(i)">
                删除
            </el-button>
        </div>
        <el-form-item
            v-if="xy"
            label="数值轴">
            <el-radio-group
                :model-value="item.axis ?? analysis.axis ?? 'LEFT'"
                @change="setAxis(i, $event)">
                <el-radio-button value="LEFT">左轴</el-radio-button>
                <el-radio-button value="RIGHT">右轴</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item
            v-if="!analysis.function"
            label="聚合方式"
            required>
            <el-select
                :model-value="item.operator"
                @change="aggregate(i, $event)">
                <el-option
                    v-for="(label, key) in operators"
                    :key="key"
                    :label="label"
                    :value="key"
                    :disabled="
                        key !== 'COUNT' ? !numbers.length : used(i, key, '')
                    " />
            </el-select>
        </el-form-item>
        <el-form-item
            v-if="item.operator !== 'COUNT'"
            label="数值属性"
            required>
            <el-select
                :model-value="item.measure || undefined"
                filterable
                placeholder="选择数值属性"
                @change="update(i, { ...item, measure: $event })">
                <el-option
                    v-for="field in numbers"
                    :key="field.code"
                    :label="field.name"
                    :value="field.code"
                    :disabled="used(i, item.operator, field.code)" />
            </el-select>
        </el-form-item>
    </template>
    <el-form-item
        v-if="
            xy &&
            !analysis.function &&
            !extra &&
            !current.fields[1] &&
            metrics.length < 4
        ">
        <el-button
            :disabled="!nextMetric"
            @click="add">
            添加系列
        </el-button>
    </el-form-item>
    <el-form-item
        v-if="widget.kind !== 'PIVOT' && !analysis.function"
        label="选择时筛选">
        <el-select
            :model-value="analysis.filterSource || undefined"
            clearable
            filterable
            placeholder="选择联动的对象集合"
            :disabled="!current.source"
            @change="filter">
            <el-option
                v-for="v in targets"
                :key="v.id"
                :value="v.id"
                :label="v.name" />
        </el-select>
    </el-form-item>
    <el-collapse
        v-if="xy"
        class="ont-axes">
        <el-collapse-item
            title="坐标轴设置"
            name="axes">
            <template
                v-for="axis in axes"
                :key="axis.scale">
                <el-form-item :label="axis.label + '标题'">
                    <el-input
                        :model-value="definitionAnalysis[axis.title]"
                        maxlength="64"
                        :placeholder="axis.placeholder"
                        @input="title(axis.title, $event)" />
                </el-form-item>
                <el-form-item :label="axis.label + '刻度'">
                    <el-radio-group
                        :model-value="
                            definitionAnalysis[axis.scale] ?? 'LINEAR'
                        "
                        @change="scale(axis.scale, $event)">
                        <el-radio-button value="LINEAR">线性</el-radio-button>
                        <el-radio-button value="LOGARITHMIC">
                            对数
                        </el-radio-button>
                    </el-radio-group>
                    <p v-if="definitionAnalysis[axis.scale] === 'LOGARITHMIC'">
                        对数轴仅绘制正数。
                    </p>
                </el-form-item>
            </template>
        </el-collapse-item>
    </el-collapse>
    <p v-if="analysis.function">
        保存后可在预览中运行函数。集合筛选变化时，图层会自动更新。
    </p>
    <p v-else>统计整个筛选结果，翻页不改变统计范围。</p>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElButton,
    ElInput,
    ElCollapse,
    ElCollapseItem,
    ElFormItem,
    ElSelect,
    ElOption,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import type {
    Widget,
    Analysis,
    Definition,
    ChartLayer,
    ChartMetric,
    Variable,
} from './api'
import type { Property } from '../runtime'
import { widgetOptions, chartFilterOptions } from './widget-library'
import FunctionSettings from './function-settings.vue'
import SourcePicker from './source-picker.vue'
import { useWidgetContext } from '../runtime/use-workshop-state'
import { setSource, clearFieldBindings } from './layout'
const emit = defineEmits<{ create: []; addSet: [variable: Variable] }>()
const widget = defineModel<Widget>({ required: true })
const props = defineProps<{
    definition: Definition
    fields: Property[]
    loading?: boolean
}>()
const definitionAnalysis = computed<Analysis>(
    () =>
        widget.value.analysis ??
        widgetOptions(widget.value.kind).analysis ?? {
            display: 'TABLE',
            measure: '',
            operator: 'COUNT',
        }
)
const active = ref(0)
const context = useWidgetContext()
const xy = computed(() => widget.value.kind === 'XY')
const layers = computed(() => definitionAnalysis.value.layers ?? [])
const names = computed(() =>
    [
        definitionAnalysis.value.layerName,
        ...layers.value.map((l) => l.name),
    ].map((n, i) => n?.trim() || '图层 ' + (i + 1))
)
const extra = computed(() => layers.value[active.value - 1])
const current = computed(() => extra.value ?? widget.value)
const analysis = computed(() => extra.value ?? definitionAnalysis.value)
const sets = computed(() =>
    props.definition.variables.filter((v) => v.kind === 'OBJECT_SET')
)
const otherSource = computed(() =>
    extra.value ? context.source(extra.value.source) : undefined
)
const loading = computed(() =>
    extra.value ? otherSource.value?.loading : props.loading
)
const fields = computed(() =>
    extra.value ? (otherSource.value?.fields ?? []) : props.fields
)
const groupingFields = computed(() => {
    if (!extra.value) return fields.value
    const other = layers.value.find(
        (l) => l !== extra.value && !l.function && l.source && l.fields[0]
    )
    const type = definitionAnalysis.value.function
        ? other &&
          context
              .source(other.source)
              ?.fields.find((f) => f.code === other.fields[0])?.type
        : props.fields.find((f) => f.code === widget.value.fields[0])?.type
    return type ? fields.value.filter((f) => f.type === type) : fields.value
})
const axes = [
    {
        label: '左轴',
        title: 'leftTitle',
        scale: 'leftScale',
        placeholder: '例如，订单数',
    },
    {
        label: '右轴',
        title: 'rightTitle',
        scale: 'rightScale',
        placeholder: '例如，销售额',
    },
] as const
function scale(key: 'leftScale' | 'rightScale', value: unknown) {
    if (value === 'LINEAR' || value === 'LOGARITHMIC')
        widget.value.analysis = { ...definitionAnalysis.value, [key]: value }
}
function inputChanged(value: unknown) {
    const useFunction = value === 'FUNCTION'
    if (useFunction === !!analysis.value.function) return
    current.value.fields = []
    current.value.source = ''
    const next = {
        measure: '',
        operator: 'COUNT' as const,
        filterSource: undefined,
        function: useFunction
            ? { refId: '', version: 0, bindings: {} }
            : undefined,
    }
    if (extra.value) Object.assign(extra.value, next)
    else
        widget.value.analysis = {
            ...definitionAnalysis.value,
            ...next,
            series: undefined,
        }
}
function title(key: 'leftTitle' | 'rightTitle', value: string) {
    widget.value.analysis = { ...definitionAnalysis.value, [key]: value }
}
function rename(name: string) {
    if (extra.value) extra.value.name = name
    else
        widget.value.analysis = { ...definitionAnalysis.value, layerName: name }
}
function addLayer() {
    if (layers.value.length >= 3) return
    const next: ChartLayer = {
        source: widget.value.source,
        fields: widget.value.fields.slice(0, 1),
        name: '',
        axis: 'RIGHT',
        display: 'LINE',
        operator: 'COUNT',
        measure: '',
    }
    widget.value.analysis = {
        ...definitionAnalysis.value,
        layers: [...layers.value, next],
    }
    active.value = layers.value.length
}
function removeLayer() {
    if (!extra.value) return
    const next = layers.value.filter((_, i) => i !== active.value - 1)
    widget.value.analysis = {
        ...definitionAnalysis.value,
        layers: next.length ? next : undefined,
    }
    active.value--
}
function sourceChanged(id: string = '') {
    if (extra.value) {
        clearFieldBindings(extra.value.function?.bindings)
        Object.assign(extra.value, {
            source: id,
            fields: [],
            filterSource: undefined,
            operator: 'COUNT',
            measure: '',
        })
    } else setSource(widget.value, id)
}
function setAxis(i: number, axis: unknown) {
    if (axis === 'LEFT' || axis === 'RIGHT')
        update(i, { ...metrics.value[i], axis })
}
const operators = {
    COUNT: '对象数',
    SUM: '求和',
    AVG: '平均值',
    MIN: '最小值',
    MAX: '最大值',
} satisfies Record<Analysis['operator'], string>
const numbers = computed(() =>
    fields.value.filter((f) => f.type === 'INTEGER' || f.type === 'DECIMAL')
)
const displays = computed<{ value: Analysis['display']; label: string }[]>(
    () =>
        widget.value.kind === 'XY'
            ? [
                  { value: 'BAR', label: '柱状图' },
                  { value: 'LINE', label: '折线图' },
                  { value: 'AREA', label: '面积图' },
                  { value: 'SCATTER', label: '散点图' },
              ]
            : [
                  { value: 'PIE', label: '饼图' },
                  { value: 'DONUT', label: '环形图' },
              ]
)
function display(value: unknown) {
    const item = displays.value.find((i) => i.value === value)
    if (!item) return
    if (extra.value) {
        if (
            value === 'BAR' ||
            value === 'LINE' ||
            value === 'AREA' ||
            value === 'SCATTER'
        )
            extra.value.display = value
    } else
        widget.value.analysis = {
            ...definitionAnalysis.value,
            display: item.value,
        }
}
function row(code: string) {
    widget.value.analysis ??= definitionAnalysis.value
    const col = current.value.fields[1]
    current.value.fields = col && col !== code ? [code, col] : [code]
}
function column(code?: string) {
    current.value.fields = code
        ? [current.value.fields[0], code]
        : current.value.fields.slice(0, 1)
}

const targets = computed(() =>
    chartFilterOptions(props.definition, current.value)
)
function filter(id?: string) {
    if (extra.value) extra.value.filterSource = id || undefined
    else
        widget.value.analysis = {
            ...definitionAnalysis.value,
            filterSource: id || undefined,
        }
}
type Metric = ChartMetric
const metrics = computed<Metric[]>(() => [
    {
        axis: analysis.value.axis,
        operator: analysis.value.operator,
        measure: analysis.value.measure,
    },
    ...(extra.value ? [] : (definitionAnalysis.value.series ?? [])),
])
function used(i: number, operator: Metric['operator'], measure: string) {
    return metrics.value.some(
        (m, index) =>
            index !== i && operator === m.operator && measure === m.measure
    )
}
const nextMetric = computed<Metric | undefined>(() => {
    if (!used(-1, 'COUNT', '')) return { operator: 'COUNT', measure: '' }
    for (const operator of ['SUM', 'AVG', 'MIN', 'MAX'] as const) {
        const field = numbers.value.find((f) => !used(-1, operator, f.code))
        if (field) return { operator, measure: field.code }
    }
    return undefined
})
function save(items: Metric[]) {
    const [first, ...rest] = items
    if (extra.value) {
        Object.assign(extra.value, first)
        return
    }
    widget.value.analysis = {
        ...definitionAnalysis.value,
        ...first,
        series: rest.length ? rest : undefined,
    }
}
function update(i: number, next: Metric) {
    save(metrics.value.map((item, index) => (index === i ? next : item)))
}
function aggregate(i: number, operator: Metric['operator']) {
    const current = metrics.value[i].measure
    update(i, {
        axis: metrics.value[i].axis,
        operator,
        measure:
            operator === 'COUNT' || used(i, operator, current) ? '' : current,
    })
}
function add() {
    if (nextMetric.value) save([...metrics.value, nextMetric.value])
}
function remove(i: number) {
    save(metrics.value.filter((_, index) => index !== i))
}
</script>
<style scoped>
.ont-layer-picker {
    display: flex;
    align-items: center;
    gap: 8px;
    width: 100%;
}
.ont-axes {
    margin-block: 12px;
}
.ont-series-heading {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-block: 8px;
}
p {
    color: var(--el-text-color-secondary);
}
</style>
