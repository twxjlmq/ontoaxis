<template>
    <section class="ont-compare">
        <div class="ont-picker">
            <b>{{ detail.name }} · V{{ detail.revision }}</b>
            <span>与</span>
            <el-select
                v-model="target"
                aria-label="选择对比版本"
                placeholder="选择对比版本"
                style="width: 180px">
                <el-option
                    v-for="version in options"
                    :key="version.revision"
                    :value="version.revision"
                    :label="'V' + version.revision" />
            </el-select>
            <el-checkbox v-model="changes">仅显示差异</el-checkbox>
        </div>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="retry++">
                重试
            </el-button>
        </el-alert>
        <p
            v-else-if="loading"
            role="status">
            正在加载版本…
        </p>
        <template v-else-if="other">
            <h3>架构比较</h3>
            <ont-data-table
                :data="rows"
                row-key="name"
                empty-text="两个版本的列定义一致">
                <column
                    label="列名"
                    prop="name"
                    min-width="140">
                    <template #default="{ row }">
                        <ont-field-type-icon
                            v-if="row.type"
                            :type="row.type"
                            decorative />
                        {{ row.name }}
                    </template>
                </column>
                <column
                    :label="'V' + detail.revision"
                    prop="left"
                    min-width="180" />
                <column
                    :label="'V' + other.revision"
                    prop="right"
                    min-width="180" />
            </ont-data-table>
        </template>
        <el-empty
            v-else
            description="暂无其他版本可供比较" />
    </section>
</template>
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import {
    ElSelect,
    ElOption,
    ElCheckbox,
    ElButton,
    ElAlert,
    ElEmpty,
    ElTableColumn,
} from 'element-plus'
import { OntDataTable, OntFieldTypeIcon } from '@ontoaxis/ui'
import { loadDetail, errorMessage, type Detail } from './api'
const { detail } = defineProps<{ detail: Detail }>()
const options = detail.versions.filter((v) => v.revision !== detail.revision)
const target = ref(options[0]?.revision),
    other = ref<Detail>(),
    error = ref(''),
    loading = ref(false),
    retry = ref(0),
    changes = ref(true)
function columns(value: Detail) {
    return new Map(
        value.fields.map((f, i) => [
            f.name,
            [
                value.plan.fields[i]?.type,
                f.meaning,
                f.unit && '单位 ' + f.unit,
                f.timeBasis && '时间口径 ' + f.timeBasis,
                f.required ? '必填' : '',
                f.unique ? '唯一' : '',
            ]
                .filter(Boolean)
                .join(' · '),
        ])
    )
}
const rows = computed(() => {
    if (!other.value) return []
    const a = columns(detail),
        b = columns(other.value),
        types = new Map(
            detail.fields.map((field, i) => [
                field.name,
                detail.plan.fields[i]?.type,
            ])
        )
    return [...new Set([...a.keys(), ...b.keys()])]
        .filter((name) => !changes.value || a.get(name) !== b.get(name))
        .map((name) => ({
            name,
            type: types.get(name),
            left: a.get(name) ?? '—',
            right: b.get(name) ?? '—',
        }))
})
const Column = ElTableColumn<(typeof rows.value)[number]>
watch(
    [target, retry],
    async ([revision], _, cleanup) => {
        if (!revision) return
        const abort = new AbortController()
        cleanup(() => abort.abort())
        loading.value = true
        error.value = ''
        other.value = undefined
        try {
            const value = await loadDetail(
                detail.summary.id,
                revision,
                abort.signal
            )
            if (!abort.signal.aborted) other.value = value
        } catch (e) {
            if (!abort.signal.aborted) error.value = errorMessage(e)
        } finally {
            if (!abort.signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-compare {
    padding: 16px;
    min-width: 0;
}
.ont-picker {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
}
</style>
