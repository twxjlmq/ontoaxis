<template>
    <section class="ont-cursor">
        <div class="ont-choice">
            <strong>同步方式</strong>
            <el-select
                v-model="field"
                aria-label="同步方式与游标列"
                filterable
                :empty-values="[null, undefined]"
                :disabled="disabled || !!reason || loading || !columns.length"
                :loading="loading">
                <el-option
                    value=""
                    label="全量同步" />
                <el-option
                    v-for="column in columns"
                    :key="column.name"
                    :value="column.name"
                    :label="
                        '增量 · ' + column.name + ' (' + column.type + ')'
                    " />
            </el-select>
            <span v-if="reason">{{ reason }}</span>
            <template v-else-if="error">
                <span>来源字段加载失败。{{ error }}</span>
                <el-button
                    link
                    type="primary"
                    :disabled="disabled"
                    @click="attempt++">
                    重新加载字段
                </el-button>
            </template>
            <span v-else-if="!loading && !columns.length">
                该版本没有可作为游标的整数列。
            </span>
        </div>
        <p v-if="field">
            请确保所选列单调递增。首次或更换列时从头读取，以后从上次成功提交的值开始，包含边界行。
            {{
                relation
                    ? '缺失的行不会结束已有关联。'
                    : '缺失的行不会标记为待删除。'
            }}预览和失败不推进进度。
        </p>
        <p v-else>
            {{
                relation
                    ? '全量匹配后，失效关联将转入历史。'
                    : '按已保存的映射全量读取，缺失的对象只标记为待删除。'
            }}预览仅计算差异。正式全量同步成功后清空增量进度。
        </p>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElSelect, ElOption, ElButton } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchDataset, type Field } from '../types/api'
const props = defineProps<{
    datasetId: string
    revision: number
    disabled: boolean
    relation?: boolean
}>()
const field = defineModel<string>({ required: true })
const { can } = usePermissions()
const columns = ref<Field[]>([]),
    loading = ref(false),
    error = ref(''),
    attempt = ref(0)
const reason = computed(() => {
    if (!props.datasetId || !props.revision)
        return props.relation
            ? '仅多对多关系数据集支持增量同步。'
            : '请先绑定数据集。'
    if (!can('dataset:definition:read'))
        return '缺少数据集读取权限，无法选择游标列。'
    return ''
})
watch(
    () => [props.datasetId, props.revision, reason.value, attempt.value],
    async (_, __, cleanup) => {
        columns.value = []
        field.value = ''
        error.value = ''
        loading.value = false
        if (reason.value) return
        const controller = new AbortController()
        cleanup(() => controller.abort())
        loading.value = true
        try {
            const dataset = await fetchDataset(
                props.datasetId,
                props.revision,
                controller.signal
            )
            if (controller.signal.aborted) return
            if (dataset.revision !== props.revision)
                throw new Error('Dataset version mismatch')
            columns.value = dataset.fields.filter(
                (c) =>
                    c.name.trim() &&
                    c.name.length <= 255 &&
                    /^(BIGINT|INTEGER|SMALLINT|TINYINT)$/i.test(c.type)
            )
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-cursor {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
    font-size: var(--el-font-size-base);
    margin-bottom: 12px;
    overflow-wrap: anywhere;
}
.ont-choice {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
.el-select {
    width: min(320px, 100%);
}
p,
span {
    margin: 0;
    color: var(--el-text-color-regular);
    line-height: 1.6;
}
</style>
