<template>
    <button
        type="button"
        class="ont-icon-picker-trigger"
        :disabled="disabled"
        aria-label="选择菜单图标"
        @click="openPicker">
        <span class="ont-icon-picker-value">
            <ont-icon :name="modelValue || 'Menu'" />
            <span class="ont-icon-picker-name">
                {{ modelValue || '请选择图标' }}
            </span>
            <span class="ont-icon-picker-change">选择图标</span>
        </span>
    </button>

    <ont-management-dialog
        v-if="open"
        title="选择图标"
        description="Lucide 开源图标库，支持搜索并预览后选择。"
        width="min(94vw, 760px)"
        @close="open = false">
        <el-input
            v-model="query"
            placeholder="搜索图标英文名称，或输入用户、设置、数据等关键词"
            aria-label="搜索图标"
            clearable />
        <div class="ont-icon-picker-summary">
            <span>共 {{ filtered.length }} 个图标</span>
            <span>已选：{{ selected || '未选择' }}</span>
        </div>
        <p
            v-if="loading"
            role="status">
            正在加载图标…
        </p>
        <el-alert
            v-else-if="failed"
            title="图标加载失败，请重试"
            type="error"
            :closable="false" />
        <el-empty
            v-else-if="!filtered.length"
            description="没有匹配的图标，请尝试其他关键词"
            :image-size="64" />
        <div
            v-else
            class="ont-icon-picker-grid">
            <button
                v-for="name in visibleNames"
                :key="name"
                class="ont-icon-choice"
                :class="{ 'is-selected': selected === `lucide:${name}` }"
                type="button"
                :aria-label="`选择图标 ${name}`"
                :aria-pressed="selected === `lucide:${name}`"
                :title="name"
                @click="selected = `lucide:${name}`">
                <ont-icon
                    class="ont-icon-choice-preview"
                    :name="`lucide:${name}`" />
                <span>{{ name }}</span>
            </button>
        </div>
        <el-pagination
            v-if="filtered.length > pageSize"
            v-model:current-page="page"
            :page-size="pageSize"
            :total="filtered.length"
            layout="prev, pager, next" />
        <template #footer>
            <el-button
                v-if="failed"
                @click="load">
                <template #icon><ont-icon name="lucide:rotate-cw" /></template>
                重试
            </el-button>
            <el-button @click="open = false">
                <template #icon><ont-icon name="lucide:x" /></template>
                取消
            </el-button>
            <el-button
                type="primary"
                :disabled="!selected || loading || failed"
                @click="confirm">
                <template #icon><ont-icon name="lucide:check" /></template>
                使用图标
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import { ElButton, ElInput, ElAlert, ElEmpty, ElPagination } from 'element-plus'
import OntIcon from '../icon.vue'
import OntManagementDialog from '../dialog/management-dialog.vue'
import { loadLucideCatalog, getLucideNames } from './lucide-catalog'
defineOptions({ name: 'OntIconPicker' })
const props = defineProps<{ modelValue: string; disabled?: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const open = ref(false),
    query = ref(''),
    selected = ref(''),
    names = ref<string[]>([]),
    page = ref(1),
    loading = ref(false),
    failed = ref(false)
const pageSize = 60
const keywords: Record<string, string> = {
    用户: 'user',
    设置: 'settings',
    数据: 'database',
    文件: 'file',
    文件夹: 'folder',
    菜单: 'menu',
    搜索: 'search',
    首页: 'house',
    图表: 'chart',
    权限: 'shield',
    锁: 'lock',
    网络: 'network',
    流程: 'workflow',
    消息: 'message',
    日历: 'calendar',
    删除: 'trash',
    编辑: 'pencil',
    链接: 'link',
    机器人: 'bot',
}
const filtered = computed(() => {
    const term = query.value.trim().toLowerCase()
    const search = keywords[term] || term
    return names.value.filter((name) => name.includes(search))
})
const visibleNames = computed(() =>
    filtered.value.slice((page.value - 1) * pageSize, page.value * pageSize)
)
watch(query, () => {
    page.value = 1
})
async function load() {
    loading.value = true
    failed.value = false
    try {
        await loadLucideCatalog()
        names.value = getLucideNames()
    } catch {
        failed.value = true
    } finally {
        loading.value = false
    }
}
function openPicker() {
    selected.value = props.modelValue.startsWith('lucide:')
        ? props.modelValue
        : ''
    query.value = ''
    page.value = 1
    open.value = true
    void load()
}
function confirm() {
    if (!selected.value || loading.value || failed.value) return
    emit('update:modelValue', selected.value)
    open.value = false
}
</script>
<style scoped>
.ont-icon-picker-trigger {
    display: flex;
    align-items: center;
    width: 100%;
    min-width: 0;
    height: var(--el-component-size, 32px);
    padding: 0 12px;
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    background: var(--el-bg-color);
    color: var(--el-text-color-regular);
    font: inherit;
    cursor: pointer;
}
.ont-icon-picker-trigger:hover {
    border-color: var(--el-border-color-hover);
}
.ont-icon-picker-trigger:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 1px;
}
.ont-icon-picker-trigger:disabled {
    cursor: not-allowed;
    opacity: 0.6;
}

.ont-icon-picker-change {
    margin-left: auto;
    color: var(--el-color-primary);
}
.ont-icon-picker-summary {
    display: flex;
    flex-wrap: wrap;
    justify-content: space-between;
    gap: 8px;
    margin: 14px 0;
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
.ont-icon-picker-grid {
    display: grid;
    grid-template-columns: repeat(6, minmax(0, 1fr));
    gap: 8px;
    margin-bottom: 16px;
}
.ont-icon-choice {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 12px 6px;
    border: 1px solid var(--el-border-color-lighter);
    border-radius: var(--el-border-radius-base);
    background: var(--el-bg-color);
    color: var(--el-text-color-regular);
    cursor: pointer;
    min-width: 0;
}
.ont-icon-choice-preview {
    font-size: 24px;
}
.ont-icon-choice span {
    width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--el-font-size-extra-small);
}
.ont-icon-choice:hover,
.ont-icon-choice.is-selected {
    border-color: var(--el-color-primary);
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-icon-choice:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 1px;
}
@media (max-width: 600px) {
    .ont-icon-picker-grid {
        grid-template-columns: repeat(4, minmax(0, 1fr));
    }
}

.ont-icon-picker-value {
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    min-width: 0;
}
.ont-icon-picker-name {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
</style>
