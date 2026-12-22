<template>
    <div class="ont-overview">
        <el-form
            :disabled="!editable"
            label-position="top"
            @submit.prevent>
            <div class="ont-pair">
                <el-form-item
                    label="名称"
                    required>
                    <el-input
                        v-model.trim="form.name"
                        maxlength="100"
                        placeholder="英文名称，如 Order" />
                </el-form-item>
                <el-form-item label="显示名称">
                    <el-input
                        v-model.trim="form.pluralName"
                        maxlength="100"
                        placeholder="如订单" />
                </el-form-item>
            </div>
            <el-form-item label="API 名称">
                <el-input
                    v-model.trim="form.code"
                    maxlength="64"
                    :disabled="
                        !editable || detail?.definition.status === 'ACTIVE'
                    "
                    :placeholder="'默认同名称 · ' + codeHint"
                    @input="codeEdited = true" />
            </el-form-item>
            <el-form-item label="说明">
                <el-input
                    v-model="form.description"
                    type="textarea"
                    :rows="3"
                    maxlength="1000"
                    placeholder="一个对象代表什么？" />
            </el-form-item>
            <div class="ont-pair">
                <el-form-item label="图标">
                    <ont-icon-picker
                        v-model="form.icon"
                        :disabled="!editable" />
                </el-form-item>
                <el-form-item label="颜色">
                    <input
                        type="color"
                        aria-label="颜色"
                        :disabled="!editable"
                        :value="form.color || '#316BD6'"
                        @input="setColor" />
                    {{ form.color }}
                </el-form-item>
                <el-form-item label="状态">
                    <el-select
                        v-model="form.status"
                        @change="changeStatus">
                        <el-option
                            v-for="(name, key) in statuses"
                            :key="key"
                            :value="key"
                            :label="name" />
                    </el-select>
                </el-form-item>
                <el-form-item label="可见性">
                    <el-select v-model="form.visibility">
                        <el-option
                            v-for="(name, key) in visibilities"
                            :key="key"
                            :value="key"
                            :label="name" />
                    </el-select>
                </el-form-item>
            </div>
            <template v-if="form.status === 'DEPRECATED'">
                <el-form-item
                    label="弃用原因"
                    required>
                    <el-input
                        v-model="form.deprecationReason"
                        maxlength="1000"
                        placeholder="填写原因及迁移建议" />
                </el-form-item>
                <div class="ont-pair">
                    <el-form-item label="计划停用日期">
                        <el-input
                            v-model="form.deprecationDate"
                            type="date" />
                    </el-form-item>
                    <el-form-item label="替代对象类型">
                        <el-button @click="picker = true">
                            {{ target || '选择类型' }}
                        </el-button>
                        <el-button
                            v-if="form.replacementId"
                            link
                            @click="select('', '')">
                            清除
                        </el-button>
                    </el-form-item>
                </div>
            </template>
        </el-form>
        <aside>
            <el-card shadow="never">
                <template #header>对象定义</template>
                <dl>
                    <dt>数据来源</dt>
                    <dd>
                        {{
                            form.datasetId
                                ? (dataset?.name || '逻辑数据集') +
                                  ' · V' +
                                  form.revision
                                : '无数据来源'
                        }}
                    </dd>
                    <dt>属性</dt>
                    <dd>{{ form.properties.length }}</dd>
                    <dt>主键</dt>
                    <dd>{{ propertyName(form.identity[0]) }}</dd>
                    <dt>标题键</dt>
                    <dd>{{ propertyName(form.titleProperty) }}</dd>
                    <dt v-if="detail">负责人</dt>
                    <dd v-if="detail">{{ detail.summary.owner }}</dd>
                </dl>
                <ont-record-details
                    v-if="detail"
                    :record="detail.summary" />
                <el-button
                    type="primary"
                    link
                    @click="emit('mapping')">
                    {{ editable ? '配置数据来源' : '查看数据来源' }}
                </el-button>
            </el-card>
        </aside>
    </div>
    <resource-picker
        v-if="picker"
        reference
        :exclude="detail?.summary.id"
        @close="picker = false"
        @type="select" />
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElButton,
    ElCard,
} from 'element-plus'
import { OntRecordDetails, OntIconPicker } from '@ontoaxis/ui'
import { fetchDetail, type Dataset, type Detail, type Definition } from './api'
import {
    statuses,
    visibilities,
    codeHint,
    deriveCode,
    displayName,
} from './rules'
import ResourcePicker from './resource-picker.vue'
const form = defineModel<Definition>({ required: true })
const props = defineProps<{
    editable: boolean
    detail?: Detail
    dataset?: Dataset
}>()
const emit = defineEmits<{ mapping: [] }>()
const picker = ref(false),
    target = ref(''),
    codeEdited = ref(false)
watch(
    () => form.value.name,
    (name, previous) => {
        if (props.detail) return
        const old = previous ?? ''
        if (
            !codeEdited.value ||
            !form.value.code ||
            form.value.code === deriveCode(old)
        )
            form.value.code = deriveCode(name)
    }
)
function setColor(event: Event) {
    if (event.target instanceof HTMLInputElement)
        form.value.color = event.target.value
}
function changeStatus() {
    if (form.value.status !== 'DEPRECATED') {
        form.value.deprecationDate = ''
        form.value.deprecationReason = ''
        select('', '')
    }
}
function propertyName(code: string) {
    return form.value.properties.find((p) => p.code === code)?.name || '未选择'
}
function select(id: string, name: string) {
    form.value.replacementId = id
    target.value = name
    picker.value = false
}
watch(
    () => form.value.replacementId,
    async (id, _, cleanup) => {
        if (!id) {
            target.value = ''
            return
        }
        const controller = new AbortController()
        cleanup(() => controller.abort())
        try {
            const result = await fetchDetail(id, 0, controller.signal)
            if (!controller.signal.aborted)
                target.value = displayName(result.definition)
        } catch {
            if (!controller.signal.aborted) target.value = '替代类型不可用'
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-overview {
    display: grid;
    grid-template-columns: minmax(0, 2fr) minmax(240px, 1fr);
    gap: 32px;
}
.ont-pair {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
}
input {
    cursor: pointer;
    margin-right: 12px;
    background: none;
    border: 0;
    width: 40px;
    height: 36px;
}
dl {
    margin: 0 0 20px;
    display: grid;
    grid-template-columns: 84px minmax(0, 1fr);
    line-height: 1.6;
    gap: 14px;
}
dt {
    color: var(--el-text-color-secondary);
}
dd {
    margin: 0;
    overflow-wrap: anywhere;
}
@media (max-width: 1080px) {
    .ont-overview {
        grid-template-columns: minmax(0, 1fr);
        gap: 12px;
    }
}
@media (max-width: 660px) {
    .ont-pair {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
