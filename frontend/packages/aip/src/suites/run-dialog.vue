<template>
    <ont-management-dialog
        :title="caseNumber ? '运行单个测试用例' : '运行评估集'"
        :description="definition.name + ' · V' + version"
        :busy="busy"
        @close="emit('close')">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item
                label="选择目标函数"
                required>
                <el-checkbox-group v-model="targets">
                    <el-checkbox
                        v-for="(t, i) in definition.targets"
                        :key="t.name"
                        :value="i + 1"
                        :disabled="busy || !allowed.includes(i + 1)">
                        {{ t.name }} ·
                        {{ t.kind === 'LOGIC' ? 'AIP Logic' : '助手' }} V{{
                            t.release
                        }}
                    </el-checkbox>
                </el-checkbox-group>
            </el-form-item>
            <el-form-item label="每个用例的迭代次数">
                <el-input-number
                    v-model="iterations"
                    :min="1"
                    :max="3"
                    :precision="0"
                    :disabled="busy" />
            </el-form-item>
            <p>
                {{ caseNumber ? cases[0].name : '全部用例' }} ·
                {{ targets.length }} 个目标 × {{ cases.length }} 条用例 ×
                {{ iterations }} 次迭代
            </p>
            <el-alert
                :title="
                    '共 ' +
                    count +
                    ' 次目标执行，单次评估最多 24 次。每个目标可能多次请求模型。'
                "
                :type="count > 24 ? 'warning' : 'info'"
                :closable="false" />
            <p v-if="cases.some((c) => c.scenario?.mode === 'ONTOLOGY')">
                每次迭代在独立的本体场景中执行动作，读取已授权的真实对象，变更不会写回正式本体。
            </p>
            <p
                v-if="
                    cases.some(
                        (c) => c.scenario && c.scenario.mode !== 'ONTOLOGY'
                    )
                ">
                逐次初始化合成对象，仅模拟变更。映射的场景属性将作为用例输入。
            </p>
            <p v-if="prepared">
                准备函数在每次迭代开始时运行，助手、函数和对象查询共享本次模拟快照。已授权的模拟数据可能作为上下文发送至模型。
            </p>
            <el-alert
                v-if="cannotPrepare"
                type="warning"
                :closable="false"
                title="运行准备函数需要 AIP Logic 执行权限。" />
            <p v-if="judges.length">
                裁判模型 · {{ judges.map((m) => m.grader?.model).join('、') }}
            </p>
            <el-checkbox
                v-model="confirmed"
                :disabled="busy">
                确认按所选版本执行并发送用例输入和已授权上下文
            </el-checkbox>
            <el-checkbox
                v-if="judges.length"
                v-model="graderConfirmed"
                :disabled="busy">
                另行确认发送实测、预期和标准至上述裁判模型
            </el-checkbox>
        </el-form>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="
                    cannotPrepare ||
                    !confirmed ||
                    !count ||
                    count > 24 ||
                    (!!judges.length && !graderConfirmed)
                "
                @click="
                    emit('run', {
                        caseNumber,
                        version,
                        targets,
                        iterations,
                        confirmed,
                        graderConfirmed,
                    })
                ">
                确认运行
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElCheckboxGroup,
    ElForm,
    ElFormItem,
    ElInputNumber,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import type { Definition, Request } from './api'
const { definition, allowed, caseNumber } = defineProps<{
    definition: Definition
    allowed: number[]
    version: number
    caseNumber: number
    busy: boolean
}>()
const emit = defineEmits<{ close: []; run: [request: Request] }>()
const targets = ref([...allowed]),
    confirmed = ref(false),
    graderConfirmed = ref(false),
    iterations = ref(1)
const cases = caseNumber ? [definition.cases[caseNumber - 1]] : definition.cases
const { canOperate } = usePermissions()
const prepared = cases.some((c) => c.scenario?.preparation)
const cannotPrepare = computed(
    () => prepared && !canOperate('/aip/logic', 'execute')
)
const count = computed(
    () => targets.value.length * cases.length * iterations.value
)
const judges = computed(() =>
    definition.metrics.filter(
        (m) =>
            m.matchMode === 'JUDGE' &&
            (!m.targets?.length ||
                m.targets.some((t) => targets.value.includes(t)))
    )
)
watch([targets, iterations], () => {
    confirmed.value = false
    graderConfirmed.value = false
})
</script>
<style scoped>
.el-checkbox {
    height: auto;
    white-space: normal;
    margin: 8px 0;
    display: flex;
}
.el-checkbox-group {
    width: 100%;
}
</style>
