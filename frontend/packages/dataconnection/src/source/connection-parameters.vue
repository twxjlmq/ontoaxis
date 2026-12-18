<template>
    <section
        class="ont-connection-parameters"
        aria-label="连接参数">
        <el-form-item
            label="连接参数"
            class="ont-parameter-picker">
            <div class="ont-parameter-header">
                <el-select
                    v-if="available.length"
                    :model-value="''"
                    :disabled="full"
                    filterable
                    aria-label="添加连接参数"
                    placeholder="搜索常用参数"
                    @change="add">
                    <el-option
                        v-for="option in available"
                        :key="option.key"
                        :value="option.key"
                        :label="option.title + ' · ' + option.key" />
                </el-select>
                <el-button
                    :disabled="full"
                    @click="add('')">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    自定义参数
                </el-button>
            </div>
        </el-form-item>
        <p
            v-if="rows.length"
            class="ont-field-help">
            {{
                full ? '已添加 16 项。' : ''
            }}参数会显示在详情中，请勿填写账号、密码或密钥。
        </p>
        <div
            v-for="(row, index) in rows"
            :key="row.id"
            class="ont-parameter-row">
            <el-input
                v-model="row.name"
                :aria-label="'参数名 ' + (index + 1)"
                maxlength="64"
                placeholder="参数名"
                autocomplete="off" />
            <el-select
                v-if="option(row.name)?.choices.length"
                v-model="row.value"
                :aria-label="row.name + ' 参数值'"
                placeholder="请选择">
                <el-option
                    v-for="item in option(row.name)?.choices"
                    :key="item"
                    :value="item"
                    :label="item" />
            </el-select>
            <el-input
                v-else
                v-model="row.value"
                :aria-label="row.name + ' 参数值'"
                :placeholder="
                    option(row.name)
                        ? '如 ' + option(row.name)?.example
                        : '参数值'
                "
                maxlength="100"
                autocomplete="off" />
            <el-button
                text
                circle
                type="danger"
                :aria-label="'移除 ' + (row.name || '参数 ' + (index + 1))"
                @click="rows.splice(index, 1)">
                <ont-icon name="lucide:trash" />
            </el-button>
            <small
                v-if="errors[index] || option(row.name)"
                :class="{ invalid: errors[index] }">
                {{ errors[index] || option(row.name)?.title }}
            </small>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Source, SourceType } from './api'

const { options } = defineProps<{ options: SourceType['parameters'] }>()
// 草稿允许空名和重名。通过校验后再转成接口的键值对象，避免覆盖其他行。
const parameters = defineModel<Source['parameters'] | null>({ required: true })
let nextId = 0
const rows = ref(
    Object.entries(parameters.value ?? {}).map(([name, value]) => ({
        id: nextId++,
        name,
        value,
    }))
)
const full = computed(() => rows.value.length >= 16)
const option = (name: string) =>
    options.find((item) => item.key === name.trim())
const names = computed(() =>
    rows.value.map((row) => row.name.trim().toLowerCase())
)
const available = computed(() =>
    options.filter((item) => !names.value.includes(item.key.toLowerCase()))
)
function add(name: string) {
    if (!full.value) rows.value.push({ id: nextId++, name, value: '' })
}
const errors = computed(() =>
    rows.value.map((row) => {
        const name = row.name.trim()
        if (!name) return row.value ? '请输入参数名' : ''
        if (!/^[a-zA-Z][a-zA-Z0-9_.-]*$/.test(name))
            return '以字母开头，可用字母、数字、点、下划线和短横线'
        if (names.value.filter((key) => key === name.toLowerCase()).length > 1)
            return '参数名不能重复'
        if (
            /^(?:user|username|password|pwd|host|port|database|databaseName|url|options|token)$/i.test(
                name
            )
        )
            return '连接目标和认证信息请通过专用字段填写'
        const preset = option(name)
        if (
            !preset &&
            options.some(
                (item) => item.key.toLowerCase() === name.toLowerCase()
            )
        )
            return '请按常用参数的大小写填写'
        if (
            !preset &&
            row.value.trim() &&
            !/^[\p{L}\p{N} _.,:+/@-]+$/u.test(row.value.trim())
        )
            return '参数值可用文字、数字、空格及 _ . , : + / @ -，请分行填写多个参数'
        if (
            preset?.choices.length &&
            row.value &&
            !preset.choices.includes(row.value)
        )
            return '请选择有效的参数值'
        return ''
    })
)
watch(
    rows,
    () => {
        const valid =
            !errors.value.some(Boolean) &&
            rows.value.every((row) => row.name.trim() && row.value.trim())
        parameters.value = valid
            ? Object.fromEntries(
                  rows.value.map((row) => [row.name.trim(), row.value.trim()])
              )
            : null
    },
    { deep: true }
)
</script>
<style scoped>
.ont-connection-parameters {
    margin-bottom: 16px;
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-regular);
}
.ont-parameter-picker {
    margin-bottom: 0;
}
.ont-parameter-header {
    width: 100%;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
}
.ont-parameter-header .el-select {
    width: calc((100% - 16px) / 2);
}
.ont-field-help {
    margin: 8px 0 0;
}
.ont-parameter-row {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto;
    align-items: center;
    gap: 4px 10px;
    margin-top: 12px;
}
.ont-parameter-row small {
    grid-column: 1/-1;
    font-size: var(--el-font-size-small);
    color: var(--el-text-color-secondary);
}
.ont-parameter-row .invalid {
    color: var(--el-color-danger);
}
@media (max-width: 480px) {
    .ont-parameter-header .el-select {
        flex: 1;
        min-width: 125px;
    }
    .ont-parameter-row {
        grid-template-columns: minmax(0, 1fr) auto;
        gap: 6px;
    }
    .ont-parameter-row > :first-child {
        grid-column: 1/-1;
    }
}
</style>
