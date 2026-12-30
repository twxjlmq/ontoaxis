<template>
    <div class="ont-preview">
        <aside
            v-if="!collapsed"
            class="ont-sidebar">
            <div class="ont-summary">
                <ont-icon name="lucide:table-2" />
                <b>{{ detail.name }}</b>
                <el-button
                    circle
                    text
                    aria-label="收起信息面板"
                    @click="collapsed = true">
                    <ont-icon name="lucide:panel-left-close" />
                </el-button>
            </div>
            <el-segmented
                v-model="left"
                block
                :options="['概览', '列']"
                aria-label="信息面板" />
            <div
                v-if="left === '概览'"
                class="ont-about">
                <p>{{ detail.description || '暂无描述' }}</p>
                <dl>
                    <dt>负责人</dt>
                    <dd>{{ detail.summary.owner }}</dd>
                    <dt>类型</dt>
                    <dd>数据集</dd>
                    <dt>列数</dt>
                    <dd>{{ detail.fields.length }}</dd>
                    <dt>更新来源</dt>
                    <dd>
                        <el-button
                            link
                            type="primary"
                            @click="emit('pipeline')">
                            <template #icon>
                                <ont-icon name="lucide:workflow" />
                            </template>
                            {{ detail.plan.name }}
                        </el-button>
                    </dd>
                    <template v-if="detail.category">
                        <dt>分类</dt>
                        <dd>{{ detail.category }}</dd>
                    </template>
                    <template v-if="detail.grain">
                        <dt>行粒度</dt>
                        <dd>{{ detail.grain }}</dd>
                    </template>
                </dl>
                <ont-record-details :record="detail.summary" />
            </div>
            <div
                v-else
                class="ont-fields">
                <button
                    v-for="(field, i) in detail.fields"
                    :key="field.name"
                    :class="{ selected: stats === i }"
                    type="button"
                    @click="inspect(i)">
                    <span class="ont-field-name">
                        <ont-field-type-icon
                            :type="detail.plan.fields[i]?.type"
                            decorative />
                        <b>{{ field.name }}</b>
                    </span>
                    <span>{{ detail.plan.fields[i]?.type }}</span>
                    <small>{{ field.meaning }} {{ field.unit }}</small>
                    <small v-if="result">
                        空值 {{ result.nullCounts[i] }} · 非空去重
                        {{ result.distinctCounts[i] }}
                    </small>
                </button>
            </div>
        </aside>
        <section class="ont-grid">
            <div class="ont-bar">
                <el-button
                    v-if="collapsed"
                    text
                    circle
                    aria-label="展开信息面板"
                    @click="collapsed = false">
                    <ont-icon name="lucide:panel-left-open" />
                </el-button>
                <b class="ont-table-name">{{ detail.name }}</b>
                <span v-if="result">
                    {{ result.rows.length }} 行{{
                        result.truncated ? '样例' : ''
                    }}
                    · {{ visible.length }} 列
                </span>
                <el-input
                    v-model="search"
                    aria-label="搜索列"
                    clearable
                    placeholder="搜索列"
                    class="ont-search">
                    <template #prefix>
                        <ont-icon name="lucide:search" />
                    </template>
                </el-input>
                <el-button
                    v-if="!busy"
                    text
                    circle
                    aria-label="刷新预览"
                    @click="refresh">
                    <ont-icon name="lucide:refresh-cw" />
                </el-button>
                <el-button
                    v-else
                    text
                    :loading="cancelling"
                    @click="stop">
                    取消读取
                </el-button>
            </div>
            <div
                v-if="filter || order"
                class="ont-bar">
                <el-tag
                    v-if="filter"
                    :closable="!busy"
                    @close="clearFilter">
                    {{ filter.field }} {{ filter.exclude ? '≠' : '=' }}
                    {{ JSON.stringify(filter.value) }}
                </el-tag>
                <el-tag
                    v-if="order"
                    :closable="!busy"
                    @close="sort()">
                    {{ order.sortField }}
                    {{ order.sortDirection === 'ASC' ? '升序' : '降序' }}
                </el-tag>
            </div>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    v-if="failed && !busy && (!failed.download || canExport)"
                    link
                    type="primary"
                    @click="execute(failed.download, failed.query)">
                    按原条件重试
                </el-button>
            </el-alert>
            <el-alert
                v-if="result?.issues.length"
                type="warning"
                :title="result.issues.join('，')"
                :closable="false" />
            <div class="ont-table">
                <p
                    v-if="busy"
                    role="status">
                    正在读取来源…
                </p>
                <el-empty
                    v-else-if="!visible.length"
                    description="未找到匹配的列" />
                <ont-data-table
                    v-else-if="result"
                    :data="rows"
                    row-key="index"
                    empty-text="无匹配结果"
                    height="100%"
                    border
                    :cell-style="{ padding: '1px 0' }"
                    :header-cell-style="{ padding: '4px 0', fontWeight: 500 }">
                    <cell-column
                        width="56"
                        fixed="left"
                        align="right">
                        <template #default="{ row }">
                            <small>{{ row.index + 1 }}</small>
                        </template>
                    </cell-column>
                    <cell-column
                        v-for="col in visible"
                        :key="col.name"
                        :label="col.name"
                        :fixed="pin === col.name ? 'left' : false"
                        min-width="169">
                        <template #header>
                            <button
                                type="button"
                                class="ont-column"
                                :disabled="busy"
                                :aria-label="col.name + ' 列菜单'"
                                @click="showMenu($event, col.index)">
                                <span class="ont-column-name">
                                    <ont-field-type-icon
                                        :type="col.type"
                                        decorative />
                                    <span>{{ col.name }}</span>
                                </span>
                                <ont-icon name="lucide:chevron-down" />
                            </button>
                        </template>
                        <template #default="{ row }">
                            <button
                                type="button"
                                class="ont-cell"
                                :title="row.values[col.index] ?? 'NULL'"
                                @click="
                                    showMenu(
                                        $event,
                                        col.index,
                                        row.values[col.index]
                                    )
                                "
                                @contextmenu.prevent="
                                    showMenu(
                                        $event,
                                        col.index,
                                        row.values[col.index]
                                    )
                                ">
                                <em v-if="row.values[col.index] === null">
                                    null
                                </em>
                                <template v-else>
                                    {{ row.values[col.index] }}
                                </template>
                            </button>
                        </template>
                    </cell-column>
                </ont-data-table>
            </div>
            <column-stats
                v-if="result && stats !== undefined"
                :result="result"
                :index="stats"
                :name="detail.fields[stats].name"
                @close="stats = undefined" />
            <div class="ont-bar">
                <small v-if="result">
                    {{ date.format(new Date(result.startedAt)) }}
                    {{ result.truncated ? ' · 已截断' : ''
                    }}{{ downloaded ? ' · 已导出 CSV' : '' }}
                </small>
                <span class="ont-spacer" />
                <el-select
                    v-model="limit"
                    class="ont-limit"
                    aria-label="预览行数上限"
                    :disabled="busy"
                    @change="refresh">
                    <el-option
                        v-for="n in [50, 100, 300, 500]"
                        :key="n"
                        :value="n"
                        :label="'最多 ' + n + ' 行'" />
                </el-select>
                <el-button
                    v-if="canExport"
                    :disabled="busy || !result"
                    @click="confirm = true">
                    <template #icon>
                        <ont-icon name="lucide:download" />
                    </template>
                    导出 CSV
                </el-button>
            </div>
        </section>
        <el-dropdown
            ref="menu"
            virtual-triggering
            :virtual-ref="anchor"
            trigger="contextmenu"
            placement="bottom-start"
            @command="command">
            <template #dropdown>
                <el-dropdown-menu>
                    <template v-if="cell === undefined">
                        <el-dropdown-item command="pin">
                            {{ pin === field ? '取消固定' : '固定列' }}
                        </el-dropdown-item>
                        <el-dropdown-item command="filter">
                            筛选
                        </el-dropdown-item>
                        <el-dropdown-item command="ASC">
                            升序排列
                        </el-dropdown-item>
                        <el-dropdown-item command="DESC">
                            降序排列
                        </el-dropdown-item>
                    </template>
                    <template v-else>
                        <el-dropdown-item
                            command="include"
                            :disabled="cell === null || cell.length > 256">
                            仅包含此值
                        </el-dropdown-item>
                        <el-dropdown-item
                            command="exclude"
                            :disabled="cell === null || cell.length > 256">
                            排除此值
                        </el-dropdown-item>
                        <el-dropdown-item command="content">
                            查看单元格内容
                        </el-dropdown-item>
                    </template>
                    <el-dropdown-item
                        divided
                        command="stats">
                        查看统计
                    </el-dropdown-item>
                    <el-dropdown-item command="copy">
                        {{ cell === undefined ? '复制列名' : '复制' }}
                    </el-dropdown-item>
                </el-dropdown-menu>
            </template>
        </el-dropdown>
        <ont-management-dialog
            v-if="editing"
            title="筛选"
            save-text="应用"
            width="min(90vw,420px)"
            @save="applyFilter"
            @close="editing = false">
            <el-form
                label-position="top"
                @submit.prevent="applyFilter">
                <el-form-item :label="field">
                    <el-radio-group v-model="exclude">
                        <el-radio-button :value="false">等于</el-radio-button>
                        <el-radio-button :value="true">不等于</el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <el-input
                    v-model="value"
                    aria-label="筛选值"
                    maxlength="256"
                    clearable
                    autofocus />
            </el-form>
        </ont-management-dialog>
        <ont-management-dialog
            v-if="showContent"
            title="单元格内容"
            @close="showContent = false">
            <pre>{{ cell ?? 'NULL' }}</pre>
        </ont-management-dialog>
        <ont-confirm-dialog
            v-if="confirm && canExport"
            title="导出 CSV"
            message="按当前筛选和排序重新读取所有列。结果超出行数上限或存在质量问题时将停止导出。"
            confirm-text="确认导出"
            confirm-icon="lucide:download"
            @close="confirm = false"
            @confirm="download" />
    </div>
</template>
<script setup lang="ts">
import { ref, shallowRef, computed, watch, nextTick } from 'vue'
import {
    ElSelect,
    ElOption,
    ElSegmented,
    ElButton,
    ElInput,
    ElTableColumn,
    ElAlert,
    ElEmpty,
    ElForm,
    ElFormItem,
    ElRadioGroup,
    ElRadioButton,
    ElTag,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
    ElMessage,
    type DropdownInstance,
} from 'element-plus'
import {
    OntRecordDetails,
    OntIcon,
    OntDataTable,
    OntFieldTypeIcon,
    OntConfirmDialog,
    OntManagementDialog,
} from '@ontoaxis/ui'
import { date, type Detail } from './api'
import { usePreview } from './use-preview'
import ColumnStats from './column-stats.vue'
const { detail, canExport, active } = defineProps<{
    detail: Detail
    canExport: boolean
    active: boolean
}>()
const emit = defineEmits<{ pipeline: [] }>()
const {
    execute,
    stop,
    result,
    busy,
    cancelling,
    downloaded,
    error,
    failed,
    limit,
    filter,
    order,
} = usePreview(detail, () => canExport)
const left = ref('概览'),
    collapsed = ref(window.matchMedia('(max-width: 1000px)').matches)
const stats = ref<number>(),
    pin = ref(''),
    search = ref(''),
    confirm = ref(false)
const rows = computed(
    () => result.value?.rows.map((values, index) => ({ values, index })) ?? []
)
const CellColumn = ElTableColumn<(typeof rows.value)[number]>
const visible = computed(() =>
    detail.plan.fields
        .map((col, index) => ({ ...col, index }))
        .filter((col) =>
            col.name.toLowerCase().includes(search.value.trim().toLowerCase())
        )
        .sort(
            (a, b) =>
                Number(b.name === pin.value) - Number(a.name === pin.value)
        )
)
const menu = ref<DropdownInstance>(),
    anchor = shallowRef<HTMLElement>(),
    selected = ref(0)
const cell = ref<string | null>(),
    showContent = ref(false),
    editing = ref(false),
    value = ref(''),
    exclude = ref(false)
const field = computed(() => detail.fields[selected.value].name)
async function showMenu(
    event: MouseEvent,
    index: number,
    content?: string | null
) {
    if (!(event.currentTarget instanceof HTMLElement)) return
    menu.value?.handleClose()
    anchor.value = event.currentTarget
    selected.value = index
    cell.value = content
    await nextTick()
    menu.value?.handleOpen()
}
function inspect(index: number) {
    stats.value = index
    if (window.matchMedia('(max-width: 1000px)').matches) collapsed.value = true
}
function command(action: string) {
    if (action === 'pin')
        pin.value = pin.value === field.value ? '' : field.value
    if (action === 'stats') inspect(selected.value)
    if (action === 'ASC' || action === 'DESC') sort(action)
    if (action === 'filter') {
        value.value =
            filter.value?.field === field.value ? filter.value.value : ''
        exclude.value =
            filter.value?.field === field.value && filter.value.exclude
        editing.value = true
    }
    if (
        (action === 'include' || action === 'exclude') &&
        typeof cell.value === 'string'
    ) {
        value.value = cell.value
        exclude.value = action === 'exclude'
        applyFilter()
    }
    if (action === 'content') showContent.value = true
    if (action === 'copy') void copy()
}
async function copy() {
    try {
        await navigator.clipboard.writeText(
            cell.value === undefined ? field.value : (cell.value ?? 'NULL')
        )
        ElMessage.success('已复制')
    } catch {
        ElMessage.error('无法访问剪贴板，请检查浏览器权限。')
    }
}
function sort(direction?: 'ASC' | 'DESC') {
    order.value = direction
        ? { sortField: field.value, sortDirection: direction }
        : undefined
    refresh()
}
function applyFilter() {
    editing.value = false
    filter.value = {
        field: field.value,
        value: value.value,
        exclude: exclude.value,
    }
    refresh()
}
function clearFilter() {
    filter.value = undefined
    refresh()
}
function refresh() {
    void execute()
}
function download() {
    confirm.value = false
    void execute(true)
}
watch(
    () => active,
    (enabled) => {
        if (enabled && !result.value && !error.value) refresh()
    },
    { immediate: true }
)
</script>
<style scoped src="./query-panel.css"></style>
