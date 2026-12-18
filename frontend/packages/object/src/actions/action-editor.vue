<template>
    <div class="ont-builder">
        <el-steps
            v-if="!view"
            :active="step"
            finish-status="success"
            simple>
            <el-step
                v-for="item in steps"
                :title="item"
                :key="item" />
        </el-steps>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <el-alert
            v-if="contextError"
            type="error"
            :title="contextError"
            :closable="false">
            <el-button
                link
                @click="readType()">
                重新加载
            </el-button>
        </el-alert>
        <el-form
            label-position="top"
            :disabled="!!view || saving"
            class="ont-action-form">
            <template
                v-if="step === 0 || view === 'rules' || view === 'version'">
                <h3>{{ view ? '动作规则' : '选择动作类型' }}</h3>
                <el-form-item
                    label="对象类型"
                    required>
                    <resource-select
                        placeholder="搜索对象类型"
                        :value="draft.typeId"
                        :label="typeName"
                        :query="findTypes"
                        @change="selectType" />
                </el-form-item>
                <el-form-item
                    label="规则"
                    required>
                    <el-radio-group
                        v-model="draft.effect"
                        @change="resetMapping">
                        <el-radio-button
                            v-for="(name, value) in effects"
                            :key="value"
                            :value="value"
                            :disabled="
                                !!view ||
                                saving ||
                                (value === 'CREATE' && !!model?.datasetId)
                            ">
                            {{ name }}
                        </el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <p v-if="model?.datasetId">
                    该类型的实例由数据集创建。可以通过动作修改由动作维护的属性。
                </p>
                <el-form-item
                    v-if="relation && draft.typeId"
                    required
                    label="关联类型">
                    <resource-select
                        :key="draft.typeId"
                        :value="draft.linkTypeId"
                        :label="relationLabel"
                        :query="outgoing(draft.typeId)"
                        placeholder="搜索从此类型出发的关联"
                        @change="selectLink" />
                </el-form-item>
            </template>
            <el-skeleton
                v-if="loading"
                animated />
            <template
                v-else-if="
                    step === 1 || view === 'rules' || view === 'version'
                ">
                <h3>属性映射与参数</h3>
                <template
                    v-if="draft.effect === 'EDIT' || draft.effect === 'CREATE'">
                    <p>
                        选择由动作填写的属性。{{
                            draft.effect === 'EDIT'
                                ? '可使用表单参数，或指定执行者不能修改的固定值。'
                                : '每个属性会生成一个同名表单参数。'
                        }}
                    </p>
                    <el-form-item
                        label="映射属性"
                        required>
                        <el-select
                            multiple
                            filterable
                            :model-value="mapped"
                            placeholder="选择要写入的属性"
                            @update:model-value="mapFields">
                            <el-option
                                v-for="p in available"
                                :key="p.code"
                                :value="p.code"
                                :label="p.name + ' · ' + types[p.type]"
                                :disabled="mandatory(p.code)" />
                        </el-select>
                    </el-form-item>
                    <div
                        v-for="p in selected"
                        :key="p.code"
                        class="ont-param">
                        <span>
                            {{ p.name }}
                            <small>{{ p.code }} · {{ types[p.type] }}</small>
                        </span>
                        <el-radio-group
                            v-if="draft.effect === 'EDIT'"
                            :model-value="isFixed(p.code)"
                            :aria-label="p.name + '取值方式'"
                            @change="changeMode(p.code, $event === true)">
                            <el-radio-button :value="false">
                                表单参数
                            </el-radio-button>
                            <el-radio-button :value="true">
                                固定值
                            </el-radio-button>
                        </el-radio-group>
                        <span v-else>表单参数</span>
                        <span
                            v-if="isFixed(p.code)"
                            aria-hidden="true"></span>
                        <el-checkbox
                            v-else
                            :model-value="draft.required.includes(p.code)"
                            @change="setRequired(p.code, $event === true)"
                            :disabled="
                                !!view ||
                                saving ||
                                mandatory(p.code) ||
                                p.required
                            ">
                            必填
                        </el-checkbox>
                        <el-form-item
                            :label="isFixed(p.code) ? '固定值' : '默认值'"
                            :required="isFixed(p.code)">
                            <parameter-input
                                :property="p"
                                v-model="draft.defaults[p.code]"
                                @update:model-value="error = ''" />
                        </el-form-item>
                    </div>
                </template>
                <el-alert
                    v-else-if="draft.effect === 'DELETE'"
                    type="warning"
                    :closable="false"
                    title="删除所选对象。若仍有有效关联，请先解除关联。" />
                <p v-else>
                    从当前对象出发，通过“{{ relationLabel }}”{{
                        draft.effect === 'LINK'
                            ? '选择要关联的目标对象'
                            : '选择要解除的现有关联'
                    }}。
                </p>
            </template>
            <template v-if="step === 2">
                <h3>元数据</h3>
                <el-form-item
                    label="动作名称"
                    required>
                    <el-input
                        v-model="draft.name"
                        maxlength="100"
                        placeholder="例如，修改订单状态" />
                </el-form-item>
                <el-form-item
                    label="API 名称"
                    required>
                    <el-input
                        v-model="draft.code"
                        :disabled="!!action"
                        maxlength="64"
                        :placeholder="codeHint" />
                </el-form-item>
                <el-form-item label="说明">
                    <el-input
                        type="textarea"
                        :rows="3"
                        maxlength="1000"
                        v-model="draft.description" />
                </el-form-item>
                <el-form-item label="状态">
                    <el-select v-model="draft.status">
                        <el-option
                            v-for="(name, value) in statuses"
                            :key="value"
                            :label="name"
                            :value="value" />
                    </el-select>
                </el-form-item>
            </template>
            <template
                v-if="step === 3 || view === 'security' || view === 'version'">
                <h3>安全与提交条件</h3>
                <p>
                    执行者必须具有动作执行权限。系统会在执行时重新校验对象版本和提交条件。
                </p>
                <template v-if="draft.effect !== 'CREATE'">
                    <el-form-item label="当前对象属性">
                        <el-select
                            v-model="draft.conditionField"
                            clearable
                            placeholder="不限制当前属性值"
                            @change="resetCondition">
                            <el-option
                                v-for="p in visible"
                                :key="p.code"
                                :label="p.name"
                                :value="p.code" />
                        </el-select>
                    </el-form-item>
                    <el-form-item
                        v-if="condition"
                        label="必须等于"
                        required>
                        <parameter-input
                            :key="condition.code"
                            v-model="draft.conditionValue"
                            :property="condition" />
                    </el-form-item>
                </template>
                <el-form-item label="审批方式">
                    <el-radio-group
                        v-model="review"
                        @change="clearReviewer">
                        <el-radio-button :value="false">
                            直接执行
                        </el-radio-button>
                        <el-radio-button :value="true">
                            人工审批
                        </el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <el-form-item
                    v-if="review"
                    label="审批人"
                    required>
                    <resource-select
                        :value="draft.reviewer"
                        :label="reviewerName || '已指定审批人'"
                        placeholder="搜索姓名或用户名"
                        :query="reviewers"
                        @change="selectReviewer" />
                </el-form-item>
            </template>
        </el-form>
        <footer v-if="!view">
            <el-button
                :disabled="saving"
                @click="emit('close')">
                取消
            </el-button>
            <el-button
                v-if="step > 0"
                :disabled="saving"
                @click="back">
                上一步
            </el-button>
            <el-button
                type="primary"
                :loading="saving"
                :disabled="loading || !!contextError"
                @click="next">
                {{ step === 3 ? '查看更改' : '下一步' }}
            </el-button>
        </footer>
        <ont-management-dialog
            v-if="confirm"
            title="查看更改"
            :busy="saving"
            save-text="保存"
            @close="confirm = false"
            @save="save">
            <h3>{{ draft.name }} · {{ statuses[draft.status] }}</h3>
            <p>
                {{ typeName }} · {{ effects[draft.effect] }} {{ relationLabel }}
            </p>
            <p
                v-for="p in selected"
                :key="p.code">
                {{ p.name }} ·
                {{
                    isFixed(p.code)
                        ? '固定值 ' + draft.defaults[p.code]
                        : '表单参数' +
                          (draft.required.includes(p.code) ? '（必填）' : '') +
                          (draft.defaults[p.code]
                              ? ' · 默认值 ' + draft.defaults[p.code]
                              : '')
                }}
            </p>
            <p v-if="condition">
                条件　{{ condition.name }} 等于 {{ draft.conditionValue }}
            </p>
            <p>
                {{
                    review
                        ? '人工审批 · ' + (reviewerName || '已指定审批人')
                        : '直接执行'
                }}
            </p>
            <el-alert
                v-if="saveError"
                :title="saveError"
                type="error"
                :closable="false" />
        </ont-management-dialog>
    </div>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
    ElCheckbox,
    ElAlert,
    ElRadioGroup,
    ElRadioButton,
    ElStep,
    ElSteps,
    ElSkeleton,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchDetail,
    findTypes,
    type Definition as Model,
    type Summary,
} from '../types/api'
import { statuses, types, codeHint } from '../types/rules'
import { fetchLink, type LinkType } from '../links/api'
import { effects, saveAction, type Action, type Definition } from './api'
import { outgoing, reviewers } from './choices'
import ParameterInput from './parameter-input.vue'
import ResourceSelect from './resource-select.vue'
const { action, view } = defineProps<{
    action?: Action
    view?: 'security' | 'rules' | 'version'
}>()
const emit = defineEmits<{
    close: []
    saved: [action: Action]
    busy: [value: boolean]
}>()
const steps = ['动作类型', '映射', '元数据', '提交条件']
const step = ref(view ? -1 : 0),
    loading = ref(false),
    saving = ref(false),
    confirm = ref(false)
const error = ref(''),
    contextError = ref(''),
    saveError = ref('')
const draft = ref<Definition>(
    action
        ? {
              ...action.definition,
              parameters: [...action.definition.parameters],
              required: [...action.definition.required],
              defaults: { ...action.definition.defaults },
          }
        : {
              name: '',
              description: '',
              code: '',
              status: 'EXPERIMENTAL',
              effect: 'EDIT',
              typeId: '',
              linkTypeId: '',
              parameters: [],
              required: [],
              defaults: {},
              conditionField: '',
              conditionValue: '',
              reviewer: '',
          }
)
const review = ref(!!draft.value.reviewer),
    reviewerName = ref(''),
    relationLabel = ref(''),
    typeName = ref(action?.typeName || '')
const model = ref<Model>()
const visible = computed(
    () => model.value?.properties.filter((p) => p.display !== 'HIDDEN') ?? []
)
const condition = computed(() =>
    visible.value.find((p) => p.code === draft.value.conditionField)
)
const available = computed(() =>
    visible.value.filter(
        (p) =>
            p.source === 'ACTION' &&
            (draft.value.effect === 'CREATE' ||
                !model.value?.identity.includes(p.code))
    )
)
// 固定值只在定义中保存，不进入请求参数。单独保留映射顺序以便切换取值方式。
const mapped = ref([
    ...new Set([
        ...draft.value.parameters,
        ...Object.keys(draft.value.defaults),
    ]),
])
function isFixed(code: string) {
    return !draft.value.parameters.includes(code)
}
function changeMode(code: string, fixed: boolean) {
    error.value = ''
    const d = draft.value
    if (fixed) {
        d.parameters = d.parameters.filter((k) => k !== code)
        d.required = d.required.filter((k) => k !== code)
        d.defaults[code] ??= ''
    } else {
        d.parameters = mapped.value.filter((k) => k === code || !isFixed(k))
        if (available.value.some((p) => p.code === code && p.required))
            setRequired(code, true)
    }
}
const selected = computed(() =>
    mapped.value.flatMap((code) =>
        available.value.filter((p) => p.code === code)
    )
)
const relation = computed(() => ['LINK', 'UNLINK'].includes(draft.value.effect))
function mandatory(code: string) {
    return (
        draft.value.effect === 'CREATE' &&
        (model.value?.identity.includes(code) ||
            available.value.some((p) => p.code === code && p.required))
    )
}
function setRequired(code: string, required: boolean) {
    const names = new Set(draft.value.required)
    if (required) names.add(code)
    else names.delete(code)
    draft.value.required = [...names]
}
function mapFields(fields: string[]) {
    const d = draft.value
    d.parameters = fields.filter(
        (code) => !mapped.value.includes(code) || !isFixed(code)
    )
    mapped.value = [...fields]
    d.required = d.parameters.filter(
        (code) =>
            d.required.includes(code) ||
            mandatory(code) ||
            available.value.some((p) => p.code === code && p.required)
    )
    d.defaults = Object.fromEntries(
        Object.entries(d.defaults).filter(([code]) => fields.includes(code))
    )
}
function resetMapping() {
    const d = draft.value
    mapped.value = []
    d.required = []
    d.defaults = {}
    d.linkTypeId = ''
    relationLabel.value = ''
    d.conditionField = ''
    d.conditionValue = ''
    mapFields(
        available.value.filter((p) => mandatory(p.code)).map((p) => p.code)
    )
}
function resetCondition(field?: string) {
    draft.value.conditionField = field || ''
    draft.value.conditionValue = ''
}
function clearReviewer() {
    draft.value.reviewer = ''
    reviewerName.value = ''
}
function selectReviewer(row?: { id: string; name: string }) {
    draft.value.reviewer = row?.id || ''
    reviewerName.value = row?.name || ''
}
function selectLink(row?: LinkType) {
    draft.value.linkTypeId = row?.id || ''
    relationLabel.value = row
        ? row.definition.forwardName + ' → ' + row.targetTypeName
        : ''
}
function selectType(row?: Summary) {
    draft.value.typeId = row?.id || ''
    typeName.value = row?.name || ''
    model.value = undefined
    resetMapping()
    void readType(true)
}
let controller: AbortController | undefined
async function readType(changed = false) {
    controller?.abort()
    const request = (controller = new AbortController())
    contextError.value = ''
    error.value = ''
    loading.value = false
    if (!draft.value.typeId) return
    loading.value = true
    try {
        const detail = await fetchDetail(draft.value.typeId, 0, request.signal)
        if (request.signal.aborted) return
        model.value = detail.definition
        if (changed) {
            if (model.value.datasetId && draft.value.effect === 'CREATE')
                draft.value.effect = 'EDIT'
            resetMapping()
        }
        if (draft.value.linkTypeId) {
            const current = await fetchLink(
                draft.value.linkTypeId,
                0,
                request.signal
            )
            if (!request.signal.aborted) selectLink(current)
        }
        if (draft.value.reviewer && !reviewerName.value && !view) {
            const result = await reviewers('', 1, request.signal)
            if (!request.signal.aborted)
                reviewerName.value =
                    result.items.find((r) => r.id === draft.value.reviewer)
                        ?.name ?? ''
        }
    } catch (e) {
        if (!request.signal.aborted) contextError.value = failureMessage(e)
    } finally {
        if (!request.signal.aborted) loading.value = false
    }
}
onMounted(() => readType())
onBeforeUnmount(() => controller?.abort())
function validate() {
    const d = draft.value
    if (!d.typeId || !model.value) return '请选择对象类型'
    if (relation.value && !d.linkTypeId) return '请选择关联类型'
    if (
        step.value === 1 &&
        ['CREATE', 'EDIT'].includes(d.effect) &&
        (!selected.value.length ||
            selected.value.length !== mapped.value.length)
    )
        return '请选择有效的映射属性'
    if (
        step.value === 1 &&
        mapped.value.some((code) => isFixed(code) && !d.defaults[code]?.trim())
    )
        return '请填写所有固定值'
    if (step.value === 2) {
        if (!d.name.trim()) return '请填写动作名称'
        if (!/^[A-Za-z][A-Za-z0-9_]{0,63}$/.test(d.code)) return codeHint
    }
    if (step.value === 3) {
        if (d.conditionField && (!condition.value || !d.conditionValue.trim()))
            return '请填写有效的提交条件'
        if (review.value && !d.reviewer) return '请选择审批人'
    }
    return ''
}
function back() {
    step.value--
    error.value = ''
}
function next() {
    error.value = validate()
    if (error.value) return
    if (step.value < 3) step.value++
    else {
        saveError.value = ''
        confirm.value = true
    }
}
async function save() {
    if (saving.value) return
    saving.value = true
    emit('busy', true)
    saveError.value = ''
    const d = draft.value
    try {
        const result = await saveAction(action?.id || '', {
            version: action?.version ?? 0,
            definition: {
                ...d,
                name: d.name.trim(),
                defaults: Object.fromEntries(
                    Object.entries(d.defaults).filter(([, v]) => v !== '')
                ),
            },
        })
        emit('saved', result)
    } catch (e) {
        saveError.value = failureMessage(e)
    } finally {
        saving.value = false
        emit('busy', false)
    }
}
</script>
<style scoped>
.ont-builder {
    display: grid;
    gap: 16px;
    margin-top: 14px;
}
.ont-action-form {
    max-width: 780px;
    width: 100%;
    margin-inline: auto;
    min-width: 0;
}
.ont-param {
    display: grid;
    gap: 12px;
    align-items: center;
    grid-template-columns: 1fr auto 64px minmax(0, 1.6fr);
    border-top: 1px solid var(--el-border-color-light);
    padding-top: 8px;
    overflow-wrap: anywhere;
}
p,
small {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
small {
    display: block;
}
footer {
    display: flex;
    justify-content: flex-end;
    position: sticky;
    bottom: 0;
    background: var(--el-bg-color);
    padding: 14px;
    border-top: 1px solid var(--el-border-color-light);
}
@media (max-width: 1080px) {
    .ont-param {
        grid-template-columns: 1fr auto 64px;
    }
    .ont-param > :last-child {
        grid-column: 1/-1;
    }
}
</style>
