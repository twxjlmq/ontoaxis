<template>
    <div class="ont-toolbar">
        <el-radio-group
            v-model="filter"
            @change="page = 1"
            aria-label="运行筛选">
            <el-radio-button value="">全部运行</el-radio-button>
            <el-radio-button value="DEAD">死信</el-radio-button>
        </el-radio-group>
        <el-button
            :loading="loading"
            @click="refresh">
            刷新
        </el-button>
    </div>
    <el-alert
        v-if="error || warning"
        :title="error || warning"
        type="error"
        :closable="false" />
    <el-skeleton
        v-if="loading"
        animated />
    <template v-else-if="data">
        <ont-data-table
            :data="data.items"
            row-key="id"
            empty-text="暂无匹配的运行">
            <column
                label="事件"
                min-width="170">
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="selected = row">
                        {{ eventLabel(row.kind, row.eventVersion) }}
                    </el-button>
                </template>
            </column>
            <column
                label="自动化版本"
                width="116">
                <template #default="{ row }">V{{ row.release }}</template>
            </column>
            <column
                label="状态"
                min-width="118">
                <template #default="{ row }">
                    <el-tag :type="tone(row.status)">
                        {{ state(row.status) }}
                    </el-tag>
                </template>
            </column>
            <column
                label="尝试次数"
                prop="attempts"
                width="98" />
            <column
                label="执行人"
                width="138"
                show-overflow-tooltip>
                <template #default="{ row }">{{ recordCreator(row) }}</template>
            </column>
            <column
                label="创建时间"
                min-width="196">
                <template #default="{ row }">
                    {{ formatRecordTime(row.audit.createTime) }}
                </template>
            </column>
        </ont-data-table>
        <el-pagination
            v-if="data.total > 20"
            v-model:current-page="page"
            :total="data.total"
            :page-size="20"
            layout="prev,pager,next" />
    </template>
    <ont-management-dialog
        v-if="selected"
        title="运行详情"
        :busy="busy"
        @close="close">
        <el-tag :type="tone(selected.status)">
            {{ state(selected.status) }}
        </el-tag>
        <p>{{ selected.message }}</p>
        <el-timeline>
            <el-timeline-item type="primary">
                {{ eventLabel(selected.kind, selected.eventVersion) }}
            </el-timeline-item>
            <el-timeline-item
                v-for="s in timeline"
                :key="s.label"
                :type="tone(s.status)">
                {{ s.label }} · {{ step(s.status) }}
                <p v-if="s.message">{{ s.message }}</p>
            </el-timeline-item>
        </el-timeline>
        <dl>
            <dt>自动化版本</dt>
            <dd>V{{ selected.release }}</dd>
            <dt>运行标识</dt>
            <dd>{{ selected.id }}</dd>
            <dt>
                {{
                    eventIdLabel(
                        selected.kind,
                        selected.kind.startsWith('SET_')
                    )
                }}
            </dt>
            <dd>{{ selected.eventId }}</dd>
            <dt>执行人</dt>
            <dd>{{ recordCreator(selected) }}</dd>
            <dt>创建时间</dt>
            <dd>{{ formatRecordTime(selected.audit.createTime) }}</dd>
            <dt>更新时间</dt>
            <dd>{{ formatRecordTime(selected.audit.updateTime) }}</dd>
        </dl>
        <el-alert
            v-if="warning"
            :title="warning"
            type="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="close">
                关闭
            </el-button>
            <el-button
                v-if="
                    selected.status === 'DEAD' &&
                    selected.actionStatus !== 'REJECTED' &&
                    !selected.steps?.some((s) => s.status === 'REJECTED') &&
                    canOperate(path, 'execute')
                "
                type="primary"
                :loading="busy"
                @click="retry">
                重新排队
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref, shallowRef } from 'vue'
import {
    ElRadioButton,
    ElRadioGroup,
    ElTableColumn,
    ElButton,
    ElTag,
    ElPagination,
    ElAlert,
    ElSkeleton,
    ElTimeline,
    ElTimelineItem,
    ElMessage,
} from 'element-plus'
import {
    OntDataTable,
    OntManagementDialog,
    recordCreator,
    formatRecordTime,
    usePermissions,
} from '@ontoaxis/ui'
import {
    fetchRuns,
    retryRun,
    path,
    states,
    steps,
    message,
    type Run,
} from './api'
import { eventLabel, eventIdLabel } from './rule-state'
import { useQuery } from './use-query'
const { id } = defineProps<{ id: string }>()
const { canOperate } = usePermissions()
const Column = ElTableColumn<Run>
const filter = ref(''),
    page = ref(1),
    selected = shallowRef<Run>(),
    warning = ref(''),
    busy = ref(false)
const { data, error, loading, refresh } = useQuery((signal) =>
    fetchRuns(id, filter.value, page.value, signal)
)
function tone(status: string) {
    if (['DEAD', 'FAILED', 'REJECTED'].includes(status)) return 'danger'
    if (['SUCCEEDED', 'SENT'].includes(status)) return 'success'
    return status === 'SKIPPED' ? 'info' : 'warning'
}
function state(status: string) {
    return (
        Object.entries(states).find(([key]) => key === status)?.[1] ??
        '未知状态'
    )
}
function step(status: string) {
    return (
        Object.entries(steps).find(([key]) => key === status)?.[1] ?? '未知状态'
    )
}
const timeline = computed(() =>
    selected.value?.steps?.length
        ? selected.value.steps.map((s) => ({
              label: s.position + '. ' + s.name,
              status: s.status,
              message: s.message,
          }))
        : [
              {
                  label: 'Logic 函数',
                  status: selected.value?.functionStatus ?? 'NONE',
              },
              { label: '动作', status: selected.value?.actionStatus ?? 'NONE' },
              {
                  label: '站内通知',
                  status: selected.value?.notificationStatus ?? 'NONE',
              },
          ]
              .filter((s) => s.status !== 'NONE')
              .map((s) => ({ ...s, message: '' }))
)
function close() {
    if (!busy.value) {
        selected.value = undefined
        warning.value = ''
    }
}
async function retry() {
    if (!selected.value || busy.value) return
    busy.value = true
    warning.value = ''
    try {
        await retryRun(selected.value)
        ElMessage.success('已重新排队')
        selected.value = undefined
        page.value = 1
        refresh()
    } catch (e) {
        warning.value = message(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
.ont-toolbar {
    display: flex;
    gap: 12px;
    flex-wrap: wrap;
    justify-content: space-between;
    margin-bottom: 14px;
}
dl {
    display: grid;
    grid-template-columns: max-content 1fr;
    gap: 8px 20px;
}
dd {
    margin: 0;
}
p,
dd {
    overflow-wrap: anywhere;
}
</style>
