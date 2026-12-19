<template>
    <ont-management-dialog
        title="编辑用例参数"
        description="重命名列时同步更新映射。删除列将同时移除对应的用例值。"
        @close="emit('close')">
        <div
            v-for="(col, index) in draft"
            :key="col.key"
            class="parameter">
            <el-input
                v-model="col.name"
                maxlength="64"
                :aria-label="'用例列 ' + (index + 1)"
                placeholder="列名" />
            <el-button
                link
                :disabled="index === 0"
                aria-label="上移"
                @click="move(index, -1)">
                <ont-icon name="lucide:arrow-up" />
            </el-button>
            <el-button
                link
                :disabled="index === draft.length - 1"
                aria-label="下移"
                @click="move(index, 1)">
                <ont-icon name="lucide:arrow-down" />
            </el-button>
            <el-button
                link
                type="danger"
                :disabled="draft.length === 1"
                @click="draft.splice(index, 1)">
                删除
            </el-button>
        </div>
        <el-button
            link
            type="primary"
            :disabled="draft.length >= 24"
            @click="draft.push({ name: '', old: '', key: key++ })">
            添加列
        </el-button>
        <el-alert
            v-if="issue"
            :title="issue"
            type="warning"
            :closable="false" />
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                type="primary"
                :disabled="!!issue"
                @click="apply">
                确定
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElInput, ElAlert } from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import type { Definition } from './api'
const { definition, columns } = defineProps<{
    definition: Definition
    columns: string[]
}>()
const emit = defineEmits<{ apply: [value: Definition]; close: [] }>()
let key = 0
const draft = ref(columns.map((name) => ({ name, old: name, key: key++ })))
const issue = computed(() => {
    const names = draft.value.map((c) => c.name.trim())
    if (
        names.some((n) => !n || Object.hasOwn(Object.prototype, n)) ||
        new Set(names).size !== names.length
    )
        return '列名不能为空、重复或使用保留名称。'
    const removed = columns.filter((n) => !draft.value.some((c) => c.old === n))
    if (
        removed.some(
            (c) =>
                definition.targets.some((t) =>
                    Object.values(t.bindings).includes(c)
                ) ||
                definition.metrics.some((m) => m.expectedColumn === c) ||
                definition.cases.some(
                    (r) =>
                        r.scenario &&
                        (Object.hasOwn(r.scenario.inputs, c) ||
                            Object.values(
                                r.scenario.preparation?.bindings ?? {}
                            ).includes(c))
                )
        )
    )
        return '请先解除要删除的列与目标、指标或场景的映射。'
    return ''
})
function move(index: number, offset: number) {
    const [col] = draft.value.splice(index, 1)
    draft.value.splice(index + offset, 0, col)
}
function apply() {
    const changed = new Map(
        draft.value.filter((c) => c.old).map((c) => [c.old, c.name.trim()])
    )
    const rename = (name: string) => changed.get(name) ?? name
    const remap = (bindings: Record<string, string>) =>
        Object.fromEntries(
            Object.entries(bindings).map(([k, v]) => [k, rename(v)])
        )
    emit('apply', {
        ...definition,
        columns: draft.value.map((c) => c.name.trim()),
        targets: definition.targets.map((t) => ({
            ...t,
            bindings: remap(t.bindings),
        })),
        metrics: definition.metrics.map((m) => ({
            ...m,
            expectedColumn: rename(m.expectedColumn),
        })),
        cases: definition.cases.map((c) => ({
            ...c,
            values: Object.fromEntries(
                draft.value.map((col) => [
                    col.name.trim(),
                    c.values[col.old] ?? '',
                ])
            ),
            scenario: c.scenario && {
                ...c.scenario,
                preparation: c.scenario.preparation && {
                    ...c.scenario.preparation,
                    bindings: remap(c.scenario.preparation.bindings),
                },
                inputs: Object.fromEntries(
                    Object.entries(c.scenario.inputs).map(([k, v]) => [
                        rename(k),
                        v,
                    ])
                ),
            },
        })),
    })
}
</script>
<style scoped>
.parameter {
    display: flex;
    gap: 8px;
    align-items: center;
    margin-bottom: 10px;
}
</style>
