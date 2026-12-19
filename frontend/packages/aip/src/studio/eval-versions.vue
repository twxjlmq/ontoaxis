<template>
    <ont-management-dialog
        title="选择版本"
        :description="agent.name + ' · 仅已发布的版本可用于评估。'"
        width="min(92vw,800px)"
        @close="emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="load(page)">
                重试
            </el-button>
        </el-alert>
        <ont-data-table
            v-else
            :data="rows"
            row-key="version"
            :empty-text="loading ? '正在加载…' : '暂无修订记录'">
            <column
                :label="logic ? '函数版本' : '助手版本'"
                width="130">
                <template #default="{ row }">
                    <el-button
                        v-if="
                            'published' in row
                                ? row.published
                                : row.release === row.version
                        "
                        link
                        type="primary"
                        @click="
                            emit('choose', { ...row, release: row.version })
                        ">
                        评估 V{{ row.version }}
                    </el-button>
                    <span v-else>V{{ row.version }} · 草稿</span>
                </template>
            </column>
            <column
                label="修订说明"
                min-width="180"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ row.note || row.name }}
                </template>
            </column>
            <ont-record-columns />
        </ont-data-table>
        <el-pagination
            v-if="total > 20"
            :total="total"
            :current-page="page"
            :page-size="20"
            layout="prev, pager, next"
            @current-change="load" />
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ElAlert, ElButton, ElPagination, ElTableColumn } from 'element-plus'
import {
    OntDataTable,
    OntManagementDialog,
    OntRecordColumns,
} from '@ontoaxis/ui'
import { useAgentList } from './use-agent-list'
import type { Summary as Agent } from './api'
import { listFunctions, type Summary as FunctionSummary } from '../logic/api'
type Summary = Agent | FunctionSummary

const { agent, logic } = defineProps<{ agent: Summary; logic: boolean }>()
const emit = defineEmits<{ choose: [row: Summary]; close: [] }>()
const Column = ElTableColumn<Summary>
const { rows, page, total, loading, error, load } = useAgentList({
    versionsOf: agent.id,
    query: logic
        ? (_, page, signal) => listFunctions('', page, signal, agent.id, true)
        : undefined,
})
</script>
