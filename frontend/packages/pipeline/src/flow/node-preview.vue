<template>
    <section class="ont-node-preview">
        <header class="ont-preview-bar">
            <el-button
                text
                :aria-expanded="expanded"
                :aria-label="expanded ? '收起预览' : '展开预览'"
                @click="expanded = !expanded">
                <ont-icon
                    :name="
                        expanded ? 'lucide:chevron-down' : 'lucide:chevron-up'
                    " />
            </el-button>
            <div
                class="ont-view-tabs"
                role="tablist"
                aria-label="预览视图">
                <button
                    v-for="tab in tabs"
                    :id="id + tab.sample"
                    :key="tab.label"
                    type="button"
                    role="tab"
                    :aria-controls="id"
                    :aria-selected="tab.sample === sample"
                    :tabindex="tab.sample === sample ? 0 : -1"
                    :disabled="busy || loading || disabled"
                    @keydown.left.prevent="focusOther($event)"
                    @keydown.right.prevent="focusOther($event)"
                    @click="show(tab.sample, false, true)">
                    <ont-icon
                        :name="
                            tab.sample ? 'lucide:table-2' : 'lucide:columns-3'
                        " />
                    {{ tab.label }}
                </button>
            </div>
            <el-button
                v-if="loading"
                text
                @click="emit('cancel')">
                <template #icon>
                    <ont-icon name="lucide:circle-stop" />
                </template>
                停止等待
            </el-button>
            <strong :title="title">{{ title || '管道输出' }}</strong>
            <slot />
            <div class="ont-filters">
                <template v-if="expanded && available">
                    <el-checkbox
                        v-if="sample && available.beforeFields.length"
                        v-model="before"
                        size="small">
                        处理前 {{ available.beforeRows.length }}
                    </el-checkbox>
                    <span
                        v-if="sample"
                        class="ont-read-info"
                        :title="
                            dateTime.format(new Date(available.readAt)) +
                            ' · 仅本次样例，不能代表全量质量'
                        ">
                        {{
                            available.beforeFields.length ||
                            available.issues.length
                                ? '样例命中 ' + available.hits
                                : '返回 ' + available.rows.length
                        }}
                        行{{ available.truncated ? ' · 已截断' : '' }}
                    </span>
                    <el-input
                        v-model="search"
                        size="small"
                        clearable
                        placeholder="搜索列名"
                        aria-label="搜索列名"
                        class="ont-search">
                        <template #prefix>
                            <ont-icon name="lucide:search" />
                        </template>
                    </el-input>
                </template>
                <el-button
                    v-if="available || !expanded"
                    text
                    :loading="loading"
                    :disabled="disabled || busy"
                    @click="show(sample, true)">
                    <template #icon>
                        <ont-icon :name="actionIcon" />
                    </template>
                    {{ action }}
                </el-button>
            </div>
        </header>
        <div
            v-show="expanded"
            :id="id"
            role="tabpanel"
            :aria-busy="loading"
            :aria-labelledby="id + sample"
            class="ont-result">
            <template v-if="available">
                <div
                    v-if="available.issues.length"
                    class="ont-warnings">
                    <el-alert
                        v-for="issue in available.issues"
                        :key="issue"
                        type="warning"
                        :title="issue"
                        :closable="false" />
                </div>
                <details
                    v-if="available.sql"
                    v-show="!sample"
                    class="ont-sql">
                    <summary>查询语句</summary>
                    <pre>{{ available.sql }}</pre>
                </details>
                <div class="ont-table-area">
                    <preview-table
                        :result="available"
                        :tab="tableView"
                        :search="search" />
                </div>
            </template>
            <div
                v-else
                class="ont-empty">
                <span v-if="disabled">{{ disabledText }}</span>
                <template v-else>
                    <el-button
                        type="primary"
                        :loading="loading"
                        :disabled="busy"
                        @click="show(sample)">
                        <template #icon>
                            <ont-icon :name="actionIcon" />
                        </template>
                        {{ action }}
                    </el-button>
                    <span>
                        {{
                            sample
                                ? modelPreview
                                    ? '最多试跑 3 行，将发送所选字段，可能产生费用'
                                    : '最多显示 20 行样例数据'
                                : '查看列名、类型和来源'
                        }}
                    </span>
                </template>
            </div>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, useId, watch } from 'vue'
import { ElAlert, ElButton, ElCheckbox, ElInput } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { dateTime, type Preview } from './api'
import PreviewTable from './preview-table.vue'

const {
    result,
    executed,
    canRun,
    busy,
    loading,
    disabled,
    modelPreview,
    disabledText = '请选择节点或输出',
    title,
} = defineProps<{
    result?: Preview
    executed: boolean
    canRun: boolean
    busy?: boolean
    loading: boolean
    disabled?: boolean
    modelPreview?: boolean
    disabledText?: string
    title?: string
}>()
const emit = defineEmits<{ run: [sample: boolean]; cancel: [] }>()
const expanded = defineModel<boolean>('expanded', { default: true })
const sampleView = defineModel<boolean>('sample', { default: true })
const sample = computed(() => canRun && sampleView.value)
const id = useId()
const search = ref('')
const before = ref(false)
const tabs = computed(() => [
    ...(canRun
        ? [{ sample: true, label: title ? '预览节点' : '运行预览' }]
        : []),
    { sample: false, label: '查看结构' },
])
// 同一次预览已包含列结构，切换视图无需再次校验或读取样例。
const tableView = computed(() => {
    if (!sample.value) return 'fields'
    return before.value ? 'before' : 'sample'
})
function resultFor(rows: boolean) {
    return rows && (!executed || !canRun) ? undefined : result
}
const available = computed(() => resultFor(sample.value))
const action = computed(() => {
    if (loading) return sample.value ? '正在读取样例…' : '正在校验结构…'
    if (available.value) return sample.value ? '刷新样例' : '刷新结构'
    return sample.value ? '运行预览' : '查看结构'
})
const actionIcon = computed(() => {
    if (available.value) return 'lucide:refresh-cw'
    return sample.value ? 'lucide:play' : 'lucide:columns-3'
})
watch(
    () => result,
    (value) => {
        if (!value) search.value = ''
        if (!value?.beforeFields.length) before.value = false
    }
)
function show(rows: boolean, refresh = false, switchingTab = false) {
    if (disabled || busy || loading) return
    sampleView.value = rows
    expanded.value = true
    if (modelPreview && switchingTab && rows) return
    if (refresh || !resultFor(rows)) emit('run', rows)
}
function focusOther(event: KeyboardEvent) {
    const button = event.currentTarget as HTMLButtonElement
    const next = button.nextElementSibling ?? button.previousElementSibling
    if (next instanceof HTMLButtonElement) next.focus()
}
</script>
<style scoped>
.ont-node-preview {
    container-type: inline-size;
    height: 100%;
    display: flex;
    flex-direction: column;
    background: var(--el-bg-color);
}
.ont-preview-bar,
.ont-view-tabs,
.ont-filters {
    display: flex;
    align-items: center;
    gap: 10px;
    white-space: nowrap;
}
.ont-preview-bar {
    flex: 0 0 48px;
    box-sizing: border-box;
    padding: 0 12px;
    overflow: auto;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-preview-bar > button,
.ont-filters button {
    padding: 6px;
    margin: 0;
}
.ont-view-tabs {
    height: 100%;
    gap: 18px;
    margin-right: 8px;
}
.ont-view-tabs button {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    height: 100%;
    background: none;
    cursor: pointer;
    font: inherit;
    font-weight: 500;
    color: var(--el-text-color-regular);
    border: 0;
    border-bottom: 2px solid transparent;
    padding: 2px 0 0;
}
.ont-view-tabs button[aria-selected='true'] {
    color: var(--el-color-primary);
    border-bottom-color: currentColor;
}
.ont-view-tabs button:disabled {
    cursor: not-allowed;
    color: var(--el-text-color-disabled);
}
strong {
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 24%;
    color: var(--el-text-color-regular);
}
.ont-filters {
    margin-left: auto;
}
.ont-search {
    width: clamp(130px, 14vw, 200px);
}
.ont-read-info,
.ont-empty {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-result {
    display: flex;
    flex-direction: column;
    min-height: 0;
    flex: 1;
}
.ont-table-area {
    min-height: 0;
    flex: 1;
}
.ont-warnings,
.ont-sql {
    overflow: auto;
    max-height: 40%;
}
.ont-sql {
    padding: 6px 14px;
}
summary {
    cursor: pointer;
    color: var(--el-text-color-regular);
}
pre {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
.ont-empty {
    margin: auto;
    display: grid;
    justify-items: center;
    gap: 8px;
    padding-inline: 12px;
    text-align: center;
}
@container (max-width: 760px) {
    .ont-preview-bar {
        gap: 6px;
        padding: 0 6px;
    }
    .ont-view-tabs {
        gap: 10px;
        margin-right: 0;
    }
    strong,
    .ont-read-info {
        display: none;
    }
}
</style>
