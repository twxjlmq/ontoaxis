<template>
    <div class="ont-operation-editor">
        <el-card
            v-for="(item, index) in modelValue"
            :key="rowKeys[index]"
            body-class="ont-form-grid"
            :body-style="{ rowGap: '12px' }"
            class="ont-operation-row">
            <el-form-item
                label="操作类型"
                required>
                <el-select
                    class="ont-field-control"
                    :model-value="item.operationTypeId"
                    aria-label="操作类型"
                    placeholder="选择操作类型"
                    @update:model-value="
                        change(index, 'operationTypeId', $event)
                    ">
                    <el-option
                        v-for="type in types"
                        :key="type.id"
                        :label="`${type.name}（${type.code}）${type.enabled ? '' : ' · 已停用'}`"
                        :value="type.id"
                        :disabled="
                            (!type.enabled &&
                                !originalTypeIds.includes(type.id)) ||
                            modelValue.some(
                                (row, other) =>
                                    other !== index &&
                                    row.operationTypeId === type.id
                            )
                        " />
                </el-select>
            </el-form-item>
            <el-form-item
                label="显示名称"
                required>
                <el-input
                    :model-value="item.name"
                    aria-label="操作显示名称"
                    placeholder="例如：导出数据"
                    maxlength="80"
                    @update:model-value="change(index, 'name', $event)" />
            </el-form-item>
            <el-form-item
                label="功能权限"
                required>
                <el-select
                    class="ont-field-control"
                    :model-value="item.permissionCode"
                    filterable
                    aria-label="操作功能权限"
                    placeholder="选择已注册功能权限"
                    @update:model-value="
                        change(index, 'permissionCode', $event)
                    ">
                    <el-option
                        v-for="permission in permissions"
                        :key="permission.code"
                        :label="`${permission.name}（${permission.code}）`"
                        :value="permission.code" />
                </el-select>
            </el-form-item>
            <el-form-item label="排序">
                <el-input-number
                    :model-value="item.sortOrder"
                    aria-label="操作排序"
                    :min="0"
                    :max="100000"
                    @update:model-value="
                        change(index, 'sortOrder', $event ?? 0)
                    " />
            </el-form-item>
            <el-form-item label="启用">
                <el-switch
                    :model-value="item.enabled"
                    aria-label="启用操作"
                    @update:model-value="
                        change(index, 'enabled', $event === true)
                    " />
            </el-form-item>
            <el-button
                type="danger"
                plain
                @click="remove(index)">
                <template #icon>
                    <ont-icon name="lucide:circle-minus" />
                </template>
                移除操作
            </el-button>
        </el-card>
        <el-button
            :disabled="modelValue.length >= 50"
            @click="add">
            <template #icon><ont-icon name="lucide:circle-plus" /></template>
            添加操作
        </el-button>
    </div>
</template>
<script lang="ts" setup>
import type { Permission } from '../permission'
import { ref } from 'vue'
import { OntIcon } from '@ontoaxis/ui'
import {
    ElCard,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElInputNumber,
    ElSwitch,
    ElButton,
} from 'element-plus'
import type { MenuOperationInput } from './api'
import type { OperationType } from '../operation-type/api'
const props = defineProps<{
    modelValue: MenuOperationInput[]
    types: OperationType[]
    permissions: Permission[]
    originalTypeIds: string[]
}>()
const emit = defineEmits<{
    'update:modelValue': [value: MenuOperationInput[]]
}>()
let nextKey = 0
const rowKeys = ref(props.modelValue.map(() => `operation-row-${nextKey++}`))
function change<K extends keyof MenuOperationInput>(
    index: number,
    key: K,
    value: MenuOperationInput[K]
) {
    emit(
        'update:modelValue',
        props.modelValue.map((item, i) =>
            i === index ? { ...item, [key]: value } : item
        )
    )
}
function add() {
    rowKeys.value.push(`operation-row-${nextKey++}`)
    emit('update:modelValue', [
        ...props.modelValue,
        {
            operationTypeId: '',
            name: '',
            permissionCode: '',
            enabled: true,
            sortOrder: props.modelValue.length,
        },
    ])
}
function remove(index: number) {
    rowKeys.value.splice(index, 1)
    emit(
        'update:modelValue',
        props.modelValue.filter((_, i) => i !== index)
    )
}
</script>
<style scoped>
.ont-operation-editor {
    width: 100%;
    min-width: 0;
}
.ont-operation-row {
    margin-bottom: 12px;
}
</style>
