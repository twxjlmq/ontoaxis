<template>
    <div class="source-bar">
        <el-radio-group
            v-model="category"
            aria-label="日志类别">
            <el-radio-button value="CHANGE">变更记录</el-radio-button>
            <el-radio-button value="HEALTH">健康监控</el-radio-button>
            <el-radio-button
                v-if="database"
                value="TABLE">
                原始表变更
            </el-radio-button>
        </el-radio-group>
        <el-button
            :loading="loading"
            @click="load(page)">
            <template #icon><ont-icon name="lucide:refresh-cw" /></template>
            刷新
        </el-button>
    </div>
    <p
        v-if="category === 'HEALTH'"
        class="ont-field-help">
        显示对已保存连接执行“测试连接”的历史结果。
    </p>
    <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false" />
    <ont-data-table
        v-else
        :data="items"
        row-key="id"
        :empty-text="loading ? '正在读取日志…' : '暂无记录'">
        <activity-column
            label="时间"
            min-width="195">
            <template #default="{ row }">
                {{ sourceDate.format(new Date(row.occurredAt)) }}
            </template>
        </activity-column>
        <activity-column
            prop="action"
            label="操作"
            min-width="120" />
        <activity-column
            label="结果"
            width="96">
            <template #default="{ row }">
                <el-tag :type="row.success ? 'success' : 'danger'">
                    {{ row.success ? '成功' : '失败' }}
                </el-tag>
            </template>
        </activity-column>
        <activity-column
            v-if="category === 'HEALTH'"
            label="耗时"
            width="112">
            <template #default="{ row }">{{ row.elapsedMs }} ms</template>
        </activity-column>
        <activity-column
            prop="detail"
            label="详情"
            min-width="226"
            show-overflow-tooltip />
        <activity-column
            label="操作人"
            min-width="120"
            show-overflow-tooltip>
            <template #default="{ row }">{{ recordCreator(row) }}</template>
        </activity-column>
    </ont-data-table>
    <div class="source-pagination">
        <el-pagination
            :total="total"
            :page-size="20"
            :current-page="page"
            layout="total, prev, pager, next"
            @current-change="load" />
    </div>
</template>
<script setup lang="ts">
import { ref, onBeforeUnmount, watch } from 'vue'
import {
    ElButton,
    ElRadioButton,
    ElRadioGroup,
    ElPagination,
    ElAlert,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { recordCreator, OntIcon, OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    loadActivity,
    sourceDate,
    type Activity,
    type Source,
    type HistoryCategory,
} from './api'
const { source, database } = defineProps<{
    source: Source
    database: boolean
}>()
const ActivityColumn = ElTableColumn<Activity>
const category = ref<HistoryCategory>('CHANGE'),
    items = ref<Activity[]>([]),
    page = ref(1),
    total = ref(0),
    loading = ref(false),
    error = ref('')
let request: AbortController | undefined
async function load(target: number) {
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    items.value = []
    error.value = ''
    try {
        const data = await loadActivity(
            source,
            category.value,
            target,
            current.signal
        )
        if (current.signal.aborted) return
        items.value = data.items
        page.value = target
        total.value = data.total
    } catch (e) {
        if (!current.signal.aborted) {
            error.value = failureMessage(e)
            total.value = 0
        }
    } finally {
        if (current === request) loading.value = false
    }
}
watch(category, () => load(1), { immediate: true })
onBeforeUnmount(() => request?.abort())
</script>
<style scoped>
.source-bar {
    margin-bottom: 18px;
}
.ont-field-help {
    margin-bottom: 12px;
}
</style>
