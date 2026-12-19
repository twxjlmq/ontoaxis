<template>
    <ont-list-page
        v-model="keyword"
        title="AIP Evals"
        description="选择发布版本，编辑测试用例、运行评估或对比不同版本的表现。"
        :search-label="logic ? '搜索函数' : '搜索助手'"
        :search-placeholder="
            logic ? '输入函数名称或说明' : '输入助手名称或说明'
        "
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions><slot /></template>
        <ont-data-table
            :data="rows"
            row-key="id"
            :empty-text="logic ? '未找到已发布的函数' : '未找到已发布的助手'">
            <column
                label="评估目标"
                min-width="190"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="open(row)">
                        {{ 'avatar' in row ? row.avatar : '' }} {{ row.name }}
                    </el-button>
                </template>
            </column>
            <column
                label="最新发布版"
                width="120">
                <template #default="{ row }">
                    <el-tag>V{{ row.release }}</el-tag>
                </template>
            </column>
            <column
                prop="description"
                label="说明"
                min-width="180"
                show-overflow-tooltip />
            <ont-record-columns />
            <column
                label="操作"
                width="182"
                fixed="right">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="open(row)">
                            打开评估集
                        </el-button>
                        <el-button
                            link
                            type="primary"
                            @click="history = row">
                            选择版本
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <eval-versions
                v-if="history"
                :agent="history"
                :logic="logic"
                @choose="open"
                @close="history = undefined" />
            <component
                :is="logic ? LogicEvals : AgentEvals"
                v-if="selected"
                :id="selected.id"
                :initial-run="selected.run"
                :release="selected.release"
                operation-path="/aip/evals"
                @dirty="dirty = $event"
                @busy="busy = $event"
                @close="close" />
            <ont-confirm-dialog
                v-if="discard"
                title="离开评估"
                message="评估集有未保存的修改，确定放弃吗？"
                confirm-icon="lucide:trash-2"
                confirm-text="放弃更改"
                @close="resolve(false)"
                @confirm="resolve(true)" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { ref, shallowRef } from 'vue'
import { ElButton, ElTableColumn, ElTag } from 'element-plus'
import {
    OntConfirmDialog,
    OntDataTable,
    OntListPage,
    OntRecordColumns,
    OntRowActions,
    useUnsavedChanges,
} from '@ontoaxis/ui'
import type { Summary as Agent } from './api'
import { listFunctions, type Summary as FunctionSummary } from '../logic/api'
import LogicEvals from '../logic/logic-evals.vue'
type Summary = Agent | FunctionSummary
import AgentEvals from './agent-evals.vue'
import EvalVersions from './eval-versions.vue'
import { useAgentList } from './use-agent-list'

const { registerLeaveGuard, logic, initial } = defineProps<{
    initial?: { id: string; release: number; run: string }
    logic: boolean
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const Column = ElTableColumn<Summary>
const history = shallowRef<Summary>()
const selected = shallowRef<
    { id: string; release: number; run?: string } | undefined
>(initial)
const dirty = ref(false)
const busy = ref(false)
const { discard, resolve } = useUnsavedChanges(dirty, busy, registerLeaveGuard)
const { rows, keyword, page, total, loading, error, search, load } =
    useAgentList({
        published: true,
        query: logic
            ? (keyword, page, signal) =>
                  listFunctions(keyword, page, signal, '', true)
            : undefined,
    })

function open(row: Summary) {
    if (!row.release || selected.value) return
    history.value = undefined
    selected.value = row
}
function close() {
    selected.value = undefined
    dirty.value = false
    busy.value = false
}
</script>
