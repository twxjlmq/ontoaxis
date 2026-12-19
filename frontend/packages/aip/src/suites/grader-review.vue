<template>
    <ont-management-dialog
        title="审核评估函数"
        :description="
            current
                ? '可在新标签页编辑计算步骤和单元测试。返回后可刷新版本，确认所选版本再绑定。'
                : '检查函数定义和测试，再将草稿保存到 Logic。关闭此窗口不会删除已保存的函数。'
        "
        width="min(94vw,860px)"
        :busy="busy || confirm"
        @close="emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <div
            v-if="current"
            class="ont-toolbar">
            <el-tag :type="current.changed ? 'info' : 'success'">
                {{
                    current.changed
                        ? '草稿 · 修订 ' + current.version
                        : '已发布 V' + current.release
                }}
            </el-tag>
            <el-button
                link
                type="primary"
                :disabled="busy"
                @click="open">
                在 Logic 中打开
                <ont-icon name="lucide:external-link" />
            </el-button>
            <el-button
                link
                :loading="busy"
                @click="refresh">
                刷新版本
            </el-button>
        </div>
        <el-form
            label-position="top"
            :disabled="busy || !!current"
            @submit.prevent>
            <div class="ont-header">
                <el-form-item
                    required
                    label="函数名称">
                    <el-input
                        v-model="definition.name"
                        placeholder="输入可识别的函数名称"
                        maxlength="100" />
                </el-form-item>
                <el-form-item
                    required
                    label="API 名称">
                    <el-input
                        v-model="definition.code"
                        placeholder="字母开头，可含数字和下划线"
                        maxlength="64" />
                </el-form-item>
            </div>
            <el-form-item label="说明">
                <el-input
                    v-model="definition.description"
                    placeholder="说明评估规则与返回值含义"
                    type="textarea"
                    maxlength="1000"
                    :rows="2" />
            </el-form-item>
        </el-form>
        <el-alert
            v-if="issue"
            :title="issue"
            type="warning"
            :closable="false" />
        <div class="ont-toolbar">
            <strong>计算步骤</strong>
            <small>{{ signature }}</small>
        </div>
        <ol>
            <li
                v-for="block in definition.blocks"
                :key="block.name">
                <code>{{ block.name }} = {{ designer.blockLabel(block) }}</code>
            </li>
        </ol>
        <div class="ont-toolbar">
            <strong>单元测试 · {{ definition.tests.length }}</strong>
            <el-tag
                v-if="assertions.length"
                :type="passed ? 'success' : 'danger'">
                {{ passed ? '全部通过' : '未全部通过' }}
            </el-tag>
        </div>
        <div class="ont-table">
            <table>
                <thead>
                    <tr>
                        <th>名称</th>
                        <th>实际输出</th>
                        <th>参考答案</th>
                        <th>期望返回值</th>
                        <th v-if="assertions.length">运行结果</th>
                    </tr>
                </thead>
                <tbody>
                    <tr
                        v-for="(test, index) in definition.tests"
                        :key="test.name">
                        <td>{{ test.name }}</td>
                        <td>{{ test.inputs.actual }}</td>
                        <td>{{ test.inputs.expected }}</td>
                        <td>{{ test.expected }}</td>
                        <td v-if="assertions.length">
                            <el-tag
                                :type="
                                    assertions[index]?.passed
                                        ? 'success'
                                        : 'danger'
                                ">
                                {{
                                    assertions[index]?.passed
                                        ? '通过'
                                        : '未通过'
                                }}
                            </el-tag>
                            {{ assertions[index]?.actual }}
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
        <p
            v-if="current && current.changed"
            class="ont-form-note">
            {{
                canTest && canPublish
                    ? '运行当前修订的全部单元测试，通过后即可确认发布。'
                    : '请由具有相应权限的用户测试并发布后，再选择已发布版本。'
            }}
        </p>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                关闭
            </el-button>
            <template v-if="!current">
                <el-button
                    :disabled="busy"
                    @click="emit('back')">
                    返回调整要求
                </el-button>
                <el-button
                    type="primary"
                    :loading="busy"
                    :disabled="!!issue"
                    @click="save">
                    保存为 Logic 草稿
                </el-button>
            </template>
            <template v-else-if="current.changed">
                <el-button
                    v-if="canTest"
                    :disabled="!!issue || busy"
                    @click="test">
                    运行单元测试
                </el-button>
                <el-button
                    v-if="canPublish && canTest"
                    type="primary"
                    :disabled="busy || !passed || !!issue"
                    @click="confirm = true">
                    发布函数
                </el-button>
            </template>
            <el-button
                v-else-if="current.release > 0 && canTest"
                type="primary"
                :disabled="!!issue"
                :loading="busy"
                @click="bind">
                使用 V{{ current.release }} 作为评估器
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="confirm && current"
        title="发布评估函数"
        :message="
            '确认发布「' +
            current.name +
            '」的修订 ' +
            current.version +
            '？发布时将重新执行单元测试，成功后可在评估器中绑定此版本。'
        "
        confirm-text="确认发布"
        confirm-icon="lucide:upload"
        @close="confirm = false"
        @confirm="publish" />
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElForm,
    ElInput,
    ElFormItem,
    ElAlert,
    ElButton,
    ElTag,
} from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    OntIcon,
    notifyListChange,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    useTools,
    type Definition,
    type FunctionSummary,
    type GraderDesigner,
} from '../tools/bindings'
import { isGrader } from './suggestion-api'

const { initial, designer } = defineProps<{
    initial: Definition
    designer: GraderDesigner
}>()
const emit = defineEmits<{
    close: []
    back: []
    bind: [summary: FunctionSummary, output: Definition['outputType']]
}>()
const tools = useTools()
const { canOperate } = usePermissions()
const canTest = computed(() => canOperate(designer.path, 'execute'))
const canPublish = computed(() => canOperate(designer.path, 'publish'))
const definition = ref(structuredClone(initial))
const current = shallowRef<FunctionSummary>()
const busy = ref(false),
    confirm = ref(false),
    error = ref('')
const assertions = shallowRef<
    Awaited<ReturnType<GraderDesigner['evaluate']>>['assertions']
>([])
const passed = computed(
    () =>
        !!assertions.value.length &&
        assertions.value.length === definition.value.tests.length &&
        assertions.value.every(
            (a, i) => a.passed && a.name === definition.value.tests[i].name
        )
)
const input = initial.inputs[0].type
const signature = computed(
    () =>
        definition.value.inputs.map((i) => i.name + ' · ' + i.type).join('，') +
        ' → ' +
        definition.value.outputType
)
const issue = computed(() => {
    if (!isGrader(definition.value, input, initial.outputType))
        return '函数签名已变化，请在 Logic 中恢复原始签名，或另选评估函数。'
    if (!definition.value.tests.length) return '请在 Logic 中补充单元测试。'
    return designer.validate(definition.value, true)
})
const controller = new AbortController()
onScopeDispose(() => controller.abort())
async function perform(task: () => Promise<void>) {
    if (busy.value) return
    busy.value = true
    error.value = ''
    try {
        await task()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}

function accept(detail: Awaited<ReturnType<GraderDesigner['saveFunction']>>) {
    if (current.value && detail.summary.id !== current.value.id)
        throw new Error('Unexpected function identity')
    if (!current.value || detail.summary.version !== current.value.version)
        assertions.value = []
    current.value = detail.summary
    definition.value = detail.definition
}

function save() {
    if (current.value || issue.value || !canOperate(designer.path, 'create'))
        return
    void perform(async () => {
        const saved = await designer.saveFunction(definition.value)
        accept(saved)
        notifyListChange(designer.path)
    })
}
function open() {
    if (current.value && !busy.value) designer.open(current.value.id)
}
function refresh() {
    const id = current.value?.id
    if (!id || confirm.value) return
    void perform(async () => {
        const detail = await tools.fetchFunction(id, 0, controller.signal)
        if (!controller.signal.aborted) accept(detail)
    })
}
useListRefresh(designer.path, refresh)

function test() {
    const draft = current.value
    if (!draft?.changed || !canTest.value || issue.value) return
    void perform(async () => {
        assertions.value = []
        const result = await designer.evaluate(
            draft,
            definition.value,
            {},
            'test',
            0
        )
        if (
            result.run.functionId !== draft.id ||
            result.run.version !== draft.version ||
            result.run.mode !== 'TEST'
        )
            throw new Error('Unexpected test version')
        assertions.value = result.assertions
        if (!passed.value || result.run.status !== 'SUCCEEDED') {
            error.value = '单元测试未通过，请在 Logic 中调整函数后重试。'
            if (result.run.status !== 'SUCCEEDED' && passed.value)
                assertions.value = []
        }
    })
}

function publish() {
    const draft = current.value
    if (!confirm.value) return
    confirm.value = false
    if (
        !draft?.changed ||
        !canPublish.value ||
        !canTest.value ||
        !passed.value ||
        issue.value
    )
        return
    void perform(async () => {
        const published = await designer.publishFunction(draft)
        accept(published)
        notifyListChange(designer.path)
    })
}

/** 按不可变发布版再次读取，避免打开编辑器后误用未发布的草稿。 */
function bind() {
    const published = current.value
    if (
        !published?.release ||
        published.changed ||
        issue.value ||
        !canTest.value
    )
        return
    void perform(async () => {
        const saved = await tools.fetchFunction(
            published.id,
            published.release,
            controller.signal
        )
        if (controller.signal.aborted) return
        if (
            saved.summary.id !== published.id ||
            saved.summary.release !== published.release ||
            !isGrader(saved.definition, input, initial.outputType)
        ) {
            error.value = '发布版本或签名已变化，请刷新后核对。'
            return
        }
        emit('bind', saved.summary, saved.definition.outputType)
    })
}
</script>
<style scoped>
.ont-toolbar {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin: 12px 0;
}
.ont-header {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 260px), 1fr));
    gap: 0 14px;
}
.ont-form-note {
    margin-top: 12px;
}
small {
    color: var(--el-text-color-secondary);
    overflow-wrap: anywhere;
}
ol {
    padding: 10px 14px 10px 36px;
    background: var(--el-fill-color-light);
    border-radius: var(--el-border-radius-base);
    line-height: 1.8;
    overflow-wrap: anywhere;
}
.ont-table {
    overflow: auto;
}
table {
    width: 100%;
    text-align: left;
    border-collapse: collapse;
    table-layout: fixed;
    min-width: 305px;
}
th,
td {
    padding: 8px 10px;
    border-bottom: 1px solid var(--el-border-color-lighter);
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
th {
    background: var(--el-fill-color-light);
}
@media (max-width: 560px) {
    th,
    td {
        padding: 8px 4px;
    }
}
</style>
