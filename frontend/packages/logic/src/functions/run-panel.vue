<template>
    <el-card
        shadow="never"
        :body-style="{
            padding: '0 14px 14px',
            overflow: 'auto',
            height: '100%',
            boxSizing: 'border-box',
        }">
        <el-tabs v-model="tab">
            <el-tab-pane
                label="运行"
                name="run">
                <el-form
                    label-position="top"
                    @submit.prevent>
                    <el-form-item
                        v-for="p in draft.inputs"
                        :key="keyOf(p)"
                        :required="p.type !== 'OBJECT_SET'">
                        <template #label>
                            <ont-form-label
                                :label="p.name + ' · ' + inputTypes[p.type]"
                                :description="p.description" />
                        </template>
                        <value-input
                            v-model="inputs[p.name]"
                            :type="p.type"
                            :label="'运行输入 ' + p.name" />
                    </el-form-item>
                    <p v-if="!draft.inputs.length">该函数无需输入参数。</p>
                </el-form>
                <el-button
                    v-if="canExecute"
                    type="primary"
                    class="ont-run"
                    :loading="busy"
                    @click="emit('run', false)">
                    <template #icon><ont-icon name="lucide:play" /></template>
                    {{ release ? '执行 V' + release : '试算草稿' }}
                </el-button>
                <el-alert
                    v-else
                    type="info"
                    title="没有执行函数权限"
                    :closable="false" />
                <el-divider />
                <div class="ont-row">
                    <b>运行结果</b>
                    <el-tag type="info">{{ types[draft.outputType] }}</el-tag>
                </div>
                <template v-if="result && result.run.mode !== 'TEST'">
                    <output>
                        {{ result.value === '' ? '""' : result.value }}
                    </output>
                    <small>{{ result.run.elapsedUs }} μs</small>
                    <el-button
                        v-if="editable"
                        :disabled="draft.tests.length >= 20"
                        class="ont-run"
                        @click="addTest(result.value)">
                        将结果保存为单元测试
                    </el-button>
                </template>
                <p v-else>运行后显示返回值。</p>
            </el-tab-pane>
            <el-tab-pane
                :label="'单元测试 (' + draft.tests.length + ')'"
                name="tests">
                <p>测试用例随函数保存，请使用示例数据。</p>
                <div class="ont-row">
                    <el-button
                        v-if="editable"
                        :disabled="draft.tests.length >= 20"
                        @click="addTest('')">
                        添加测试
                    </el-button>
                    <el-button
                        v-if="canExecute && !release"
                        type="primary"
                        :loading="busy"
                        :disabled="!draft.tests.length"
                        @click="emit('run', true)">
                        运行全部
                    </el-button>
                </div>
                <p v-if="!draft.tests.length">暂无测试用例。</p>
                <el-alert
                    v-if="result?.run.mode === 'TEST'"
                    :type="
                        result.run.status === 'SUCCEEDED' ? 'success' : 'error'
                    "
                    :closable="false"
                    :title="
                        '通过 ' +
                        result.assertions.filter((a) => a.passed).length +
                        ' / ' +
                        result.assertions.length
                    " />
                <el-card
                    v-for="(example, i) in draft.tests"
                    :key="keyOf(example)"
                    shadow="never"
                    :body-style="{ padding: '12px' }"
                    class="ont-case">
                    <el-form
                        label-position="top"
                        :disabled="!editable"
                        @submit.prevent>
                        <div class="ont-row">
                            <el-input
                                v-model="example.name"
                                maxlength="100"
                                aria-label="测试名称" />
                            <el-button
                                v-if="editable"
                                circle
                                text
                                aria-label="移除测试"
                                @click="draft.tests.splice(i, 1)">
                                <ont-icon name="lucide:x" />
                            </el-button>
                        </div>
                        <el-form-item
                            v-for="p in draft.inputs"
                            :key="keyOf(p)"
                            :label="p.name + ' · ' + inputTypes[p.type]"
                            :required="p.type !== 'OBJECT_SET'">
                            <value-input
                                v-model="example.inputs[p.name]"
                                :label="'测试输入 ' + p.name"
                                :type="p.type" />
                        </el-form-item>
                        <el-form-item
                            label="期望输出"
                            required>
                            <value-input
                                v-model="example.expected"
                                :type="draft.outputType"
                                label="期望输出" />
                        </el-form-item>
                    </el-form>
                    <el-alert
                        v-if="result?.assertions[i]"
                        :closable="false"
                        :type="
                            result.assertions[i].passed ? 'success' : 'error'
                        "
                        :title="
                            result.assertions[i].passed ? '通过' : '未通过'
                        ">
                        <div v-if="!result.assertions[i].passed">
                            {{ result.assertions[i].message }}
                        </div>
                        <div
                            v-if="
                                result.assertions[i].passed ||
                                result.assertions[i].actual ||
                                result.assertions[i].message ===
                                    '结果与预期不一致'
                            ">
                            实际输出
                            {{ JSON.stringify(result.assertions[i].actual) }}
                        </div>
                    </el-alert>
                </el-card>
            </el-tab-pane>
        </el-tabs>
    </el-card>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElDivider,
    ElForm,
    ElFormItem,
    ElInput,
    ElTabPane,
    ElTabs,
    ElTag,
} from 'element-plus'
import { OntIcon, OntFormLabel, usePermissions } from '@ontoaxis/ui'
import { type Definition, type Result, path } from './api'
import { keyOf, types, inputTypes, values } from './operators'
import ValueInput from './value-input.vue'
defineProps<{
    release: number
    editable: boolean
    busy: boolean
    result?: Result
}>()
const emit = defineEmits<{ run: [test: boolean] }>()
const draft = defineModel<Definition>({ required: true })
const inputs = defineModel<Record<string, string>>('inputs', { required: true })
const { canOperate } = usePermissions()
const canExecute = computed(() => canOperate(path, 'execute'))
const tab = ref('run')
function addTest(expected: string) {
    const tests = draft.value.tests
    let i = 1
    while (tests.some((t) => t.name === '测试 ' + i)) i++
    tests.unshift({
        name: '测试 ' + i,
        inputs: values(draft.value, inputs.value),
        expected,
    })
    tab.value = 'tests'
}
</script>
<style scoped>
.ont-run {
    width: 100%;
    margin-top: 12px;
}
.ont-row {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 12px;
}
.ont-case {
    margin-top: 14px;
}
output {
    display: block;
    font-size: 18px;
    color: var(--el-color-primary);
    margin: 16px 0 4px;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
p,
small {
    color: var(--el-text-color-secondary);
    font-size: 13px;
    line-height: 1.6;
}
</style>
