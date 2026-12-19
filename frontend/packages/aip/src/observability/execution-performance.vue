<template>
    <section
        class="ont-performance"
        aria-label="异常与成本">
        <header>
            <h3>异常分布</h3>
            <small>
                按执行段类型和错误码汇总，最多展示 50
                组。可查看最近一次失败的链路。
            </small>
        </header>
        <ont-data-table
            :data="data.errors"
            size="small"
            empty-text="当前范围内没有失败的执行段">
            <failure
                label="错误码"
                min-width="190"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <code>{{ row.code || '未记录' }}</code>
                </template>
            </failure>
            <failure
                label="执行段类型"
                width="130">
                <template #default="{ row }">
                    {{ resourceKinds.get(row.kind) ?? row.kind }}
                </template>
            </failure>
            <failure
                label="失败次数"
                min-width="185">
                <template #default="{ row }">
                    <div class="ont-volume">
                        <span
                            :style="{
                                width: (row.count * 100) / maxCount + '%',
                            }"></span>
                        {{ row.count.toLocaleString() }}
                    </div>
                </template>
            </failure>
            <failure
                label="最近发生 (UTC+8)"
                width="190">
                <template #default="{ row }">
                    {{ displayTime(row.lastAt) }}
                </template>
            </failure>
            <failure
                label="操作"
                width="180"
                fixed="right">
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="emit('open', row)">
                        最近链路
                    </el-button>
                    <el-button
                        v-if="row.code"
                        type="primary"
                        link
                        @click="emit('logs', row)">
                        筛选日志
                    </el-button>
                </template>
            </failure>
        </ont-data-table>
        <header>
            <h3>模型成本估算</h3>
            <small>
                同名模型合并统计，最多展示 50 个。输入与输出使用相同币种的每百万
                Token 单价，支持 6 位小数。
            </small>
        </header>
        <p>
            单价只在当前页面临时使用。估算仅包含已上报的
            Token，部分上报时费用可能偏低。
        </p>
        <ont-data-table
            :data="data.models"
            size="small"
            empty-text="当前范围内没有模型调用">
            <model
                label="模型"
                min-width="155"
                prop="model"
                show-overflow-tooltip />
            <model
                label="完整上报 / 调用"
                width="130"
                align="right">
                <template #default="{ row }">
                    {{ row.reported.toLocaleString() }} /
                    {{ row.calls.toLocaleString() }}
                </template>
            </model>
            <model
                v-for="column in metrics"
                :key="column.field"
                :label="column.label"
                width="128"
                align="right">
                <template #default="{ row }">
                    {{
                        row.reported || row[column.field]
                            ? row[column.field].toLocaleString()
                            : '—'
                    }}
                </template>
            </model>
            <model
                v-for="column in prices"
                :key="column.field"
                :label="column.label"
                width="144">
                <template #default="{ row }">
                    <el-input
                        :aria-label="row.model + ' ' + column.label"
                        :model-value="
                            rates.get(row.model)?.[column.field] ?? ''
                        "
                        :disabled="
                            !row.reported &&
                            !row.inputTokens &&
                            !row.outputTokens
                        "
                        inputmode="decimal"
                        maxlength="19"
                        size="small"
                        placeholder="未填写"
                        @update:model-value="
                            update(row.model, column.field, $event)
                        " />
                </template>
            </model>
            <model
                label="估算金额"
                min-width="150"
                align="right">
                <template #default="{ row }">
                    <strong>{{ estimate(row, rates.get(row.model)) }}</strong>
                </template>
            </model>
        </ont-data-table>
    </section>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElInput, ElButton, ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import type { ExecutionLogs, ExecutionError, ExecutionModel } from './api'
import { displayTime, resourceKinds } from './execution'
import { estimate, type ModelRate } from './cost'
const { data, rates } = defineProps<{
    data: ExecutionLogs
    rates: ReadonlyMap<string, ModelRate>
}>()
const emit = defineEmits<{
    change: [model: string, rate: ModelRate]
    open: [group: ExecutionError]
    logs: [group: ExecutionError]
}>()
const Failure = ElTableColumn<ExecutionError>
const Model = ElTableColumn<ExecutionModel>
const maxCount = computed(() =>
    Math.max(1, ...data.errors.map((group) => group.count))
)
const prices = [
    { field: 'input', label: '输入单价' },
    { field: 'output', label: '输出单价' },
] as const
const metrics = [
    { field: 'inputTokens', label: '输入 Token' },
    { field: 'outputTokens', label: '输出 Token' },
] as const
function update(model: string, field: keyof ModelRate, value: string) {
    const rate = rates.get(model) ?? { input: '', output: '' }
    emit('change', model, { ...rate, [field]: value.trim() })
}
</script>
<style scoped>
.ont-performance {
    padding: 0 0 18px;
    font-variant-numeric: tabular-nums;
}
header {
    padding: 18px 20px 12px;
    display: flex;
    gap: 8px 16px;
    align-items: center;
    flex-wrap: wrap;
}
h3 {
    margin: 0;
    font-size: 16px;
    font-weight: 600;
}
small,
p {
    color: var(--el-text-color-regular);
    font-size: 13px;
}
p {
    margin: 0 20px 14px;
}
code {
    color: var(--el-color-danger);
}
.ont-volume {
    display: grid;
    grid-template-columns: 1fr 5em;
    align-items: center;
    gap: 10px;
}
.ont-volume span {
    background: var(--el-color-danger-light-3);
    border-radius: 2px;
    height: 8px;
    min-width: 2px;
}
</style>
