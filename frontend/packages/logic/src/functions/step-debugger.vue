<template>
    <el-card
        shadow="never"
        :body-style="{
            padding: '14px',
            overflow: 'auto',
            height: '100%',
            boxSizing: 'border-box',
        }">
        <header>
            <ont-icon name="lucide:bug" />
            <b>调试器</b>
            <small v-if="result?.steps.length">
                {{ result.run.elapsedUs }} μs
            </small>
        </header>
        <p>试算后可查看每个步骤的结果与耗时。</p>
        <el-empty
            v-if="!definition.blocks.length"
            :image-size="72"
            description="添加步骤后在这里查看执行顺序" />
        <template
            v-for="(block, i) in definition.blocks"
            :key="keyOf(block)">
            <div
                class="ont-connector"
                v-if="i">
                <ont-icon name="lucide:arrow-down" />
            </div>
            <el-card
                shadow="never"
                :body-style="{ padding: '12px' }">
                <header>
                    <el-tag :type="steps.has(block.name) ? 'success' : 'info'">
                        {{ i + 1 }}
                    </el-tag>
                    <b>{{ block.name }}</b>
                </header>
                <code>{{ blockLabel(block) }}</code>
                <template
                    v-for="step in [steps.get(block.name)]"
                    :key="step?.name">
                    <template v-if="step">
                        <output>
                            {{ step.value === '' ? '""' : step.value }}
                        </output>
                        <small>{{ step.type }} · {{ step.elapsedUs }} μs</small>
                    </template>
                </template>
            </el-card>
        </template>
    </el-card>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElCard, ElTag, ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { keyOf, types, blockLabel } from './operators'
import type { Definition, Result } from './api'
const { result } = defineProps<{ definition: Definition; result?: Result }>()
const steps = computed(
    () =>
        new Map(
            result?.steps.map((step) => [
                step.name,
                { ...step, type: displayType(step.type) },
            ])
        )
)
function displayType(value: string) {
    return Object.entries(types).find(([key]) => key === value)?.[1] ?? value
}
</script>
<style scoped>
header {
    display: flex;
    align-items: center;
    gap: 8px;
    overflow-wrap: anywhere;
}
header b {
    flex: 1;
}
code,
output {
    display: block;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    margin: 10px 0 4px;
}
output {
    color: var(--el-color-success);
    font-weight: 600;
}
code,
small,
p,
.ont-connector {
    color: var(--el-text-color-secondary);
}
p {
    font-size: 13px;
    line-height: 1.6;
}
.ont-connector {
    padding: 4px 0;
    text-align: center;
}
</style>
