<template>
    <ont-management-dialog
        :title="`查看字典 · ${dictionary.name}`"
        width="min(94vw, 720px)"
        @close="emit('close')">
        <el-tabs
            v-model="tab"
            @tab-change="changeTab">
            <el-tab-pane
                label="当前定义"
                name="current" />
            <el-tab-pane
                label="发布历史"
                name="history"
                :disabled="!dictionary.publishedVersion" />
        </el-tabs>
        <el-alert
            v-if="tab === 'history' && error"
            type="error"
            :title="error"
            :closable="false" />
        <el-button
            v-if="tab === 'history' && error"
            @click="load(page)">
            <template #icon><ont-icon name="lucide:rotate-cw" /></template>
            重试
        </el-button>
        <p
            v-else-if="tab === 'history' && loading"
            role="status">
            正在加载发布记录…
        </p>
        <template v-else-if="shown">
            <div class="ont-dialog-section-heading">
                <h3>{{ shown.name }} · {{ shown.code }}</h3>
                <ont-status-tag :enabled="shown.enabled" />
            </div>
            <p
                v-if="tab === 'history'"
                class="ont-field-help">
                发布版本 V{{ shown.version }} · 按发布时间倒序排列
            </p>
            <ont-data-table
                :data="shown.items"
                empty-text="暂无字典项">
                <item-column
                    prop="name"
                    label="选项名称"
                    min-width="145"
                    show-overflow-tooltip />
                <item-column
                    prop="code"
                    label="编码"
                    min-width="130"
                    show-overflow-tooltip />
                <item-column
                    prop="sortOrder"
                    label="排序"
                    width="75" />
                <item-column
                    label="状态"
                    width="95">
                    <template #default="{ row }">
                        <ont-status-tag :enabled="row.enabled" />
                    </template>
                </item-column>
            </ont-data-table>
        </template>
        <template #footer>
            <el-pagination
                v-if="tab === 'history' && total > 1"
                :current-page="page"
                :page-size="1"
                :total="total"
                :disabled="loading"
                layout="prev, pager, next"
                :pager-count="5"
                size="small"
                @current-change="load" />
            <el-button @click="emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElPagination,
    ElTableColumn,
    ElTabs,
    ElTabPane,
} from 'element-plus'
import {
    OntManagementDialog,
    OntDataTable,
    OntIcon,
    OntStatusTag,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchRelease, type Dictionary } from './api'

defineOptions({ name: 'OntDictionaryView' })
const ItemColumn = ElTableColumn<Dictionary['items'][number]>
const props = defineProps<{ dictionary: Dictionary }>()
const emit = defineEmits<{ close: [] }>()
const tab = ref('current')
const page = ref(1)
const total = ref(0)
const release = ref<Dictionary>()
const shown = computed(() =>
    tab.value === 'current' ? props.dictionary : release.value
)
const error = ref('')
const loading = ref(false)
function changeTab() {
    if (tab.value === 'history' && !release.value) void load(1)
}
async function load(next: number) {
    if (loading.value) return
    page.value = next
    loading.value = true
    error.value = ''
    try {
        const result = await fetchRelease(props.dictionary.id, next)
        release.value = result.items[0]
        total.value = result.total
        if (!release.value) error.value = '未找到对应的发布版本。'
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
</script>
