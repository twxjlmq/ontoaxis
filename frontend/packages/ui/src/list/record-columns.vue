<template>
    <el-table-column
        v-if="!timeOnly"
        :label="compact ? '更新信息' : action + '人'"
        :min-width="compact ? 182 : 112"
        show-overflow-tooltip>
        <template #default="{ row }">
            <el-popover
                v-if="row.audit && action === '更新'"
                trigger="click"
                width="268"
                placement="bottom-start">
                <template #reference>
                    <el-button
                        link
                        title="查看创建与更新信息"
                        @click.stop>
                        {{ latestRecord(row).name }}
                    </el-button>
                </template>
                <ont-record-details :record="row" />
            </el-popover>
            <template v-else>{{ latestRecord(row).name }}</template>
            <div v-if="compact">{{ latestRecord(row).time }}</div>
            <slot :row="row" />
        </template>
    </el-table-column>
    <el-table-column
        v-if="!compact"
        :label="action + '时间'"
        width="192">
        <template #default="{ row }">
            {{ latestRecord(row).time }}
        </template>
    </el-table-column>
</template>

<script lang="ts" setup>
import OntRecordDetails from './record-details.vue'
import { ElButton, ElPopover, ElTableColumn } from 'element-plus'
import { latestRecord } from './record-display'
defineOptions({ name: 'OntRecordColumns' })
const { action = '更新' } = defineProps<{
    action?: '更新' | '授权' | '绑定'
    timeOnly?: boolean
    compact?: boolean
}>()
</script>
