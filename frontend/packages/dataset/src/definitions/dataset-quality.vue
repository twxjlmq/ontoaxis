<template>
    <section class="ont-checks">
        <header>
            <strong>检查报告 · 数据集 V{{ revision }}</strong>
            <el-button
                :loading="loading"
                @click="refresh">
                刷新
            </el-button>
        </header>
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error" />
        <div
            v-if="data"
            class="ont-panels">
            <section>
                <p>最近 50 次批量读取。普通预览与取消不生成报告。</p>
                <ont-data-table
                    :data="data.reports"
                    size="small"
                    row-key="id"
                    empty-text="此版本暂无检查报告"
                    max-height="510">
                    <column
                        label="状态"
                        width="84">
                        <template #default="{ row }">
                            <el-tag
                                :type="
                                    row.status === 'PASSED'
                                        ? 'success'
                                        : row.status === 'WARNING'
                                          ? 'warning'
                                          : 'danger'
                                ">
                                {{ qualityStatuses[row.status] }}
                            </el-tag>
                        </template>
                    </column>
                    <column
                        label="开始时间"
                        min-width="174">
                        <template #default="{ row }">
                            {{ date.format(new Date(row.startedAt)) }}
                        </template>
                    </column>
                    <column
                        label="读取行数"
                        min-width="96"
                        align="right"
                        prop="rowCount" />
                    <column
                        label="检查说明"
                        min-width="180">
                        <template #default="{ row }">
                            {{ row.reason || '—' }}
                        </template>
                    </column>
                    <column
                        label="规则版本"
                        width="85">
                        <template #default="{ row }">
                            {{
                                row.ruleVersion ? 'V' + row.ruleVersion : '默认'
                            }}
                        </template>
                    </column>
                    <column
                        label="读取号"
                        min-width="190"
                        prop="id"
                        show-overflow-tooltip />
                </ont-data-table>
            </section>
            <aside>
                <header>
                    <strong>行数检查</strong>
                    <el-button
                        v-if="editable"
                        link
                        type="primary"
                        @click="edit">
                        配置规则
                    </el-button>
                </header>
                <dl>
                    <dt>规则版本</dt>
                    <dd>
                        {{
                            data.rule.version ? 'V' + data.rule.version : '默认'
                        }}
                    </dd>
                    <dt>最少行数</dt>
                    <dd>{{ data.rule.minimumRows }}</dd>
                    <dt>最多行数</dt>
                    <dd>{{ data.rule.maximumRows || '不限' }}</dd>
                    <dt>变化幅度</dt>
                    <dd>
                        {{
                            data.rule.changePercent
                                ? '± ' + data.rule.changePercent + '%'
                                : '关闭'
                        }}
                    </dd>
                </dl>
                <p>
                    全量读取时检查行数。变化幅度以此版本上一次通过检查的全量读取为基准。
                </p>
                <p>
                    增量和按条件读取只检查已有质量问题。阈值告警不改变原有的质量阻断规则。
                </p>
            </aside>
        </div>
        <ont-management-dialog
            v-if="form && editable"
            title="配置行数检查"
            :description="
                '仅对数据集 V' +
                revision +
                ' 的后续全量读取生效，不会立即扫描来源。'
            "
            width="min(96vw,540px)"
            save-text="保存"
            :busy="saving"
            :save-disabled="!!invalid || conflict"
            @close="form = undefined"
            @save="save">
            <el-form
                label-position="top"
                :disabled="saving"
                @submit.prevent>
                <el-form-item label="最少行数">
                    <el-input-number
                        v-model="form.minimumRows"
                        aria-label="最少行数"
                        :min="0"
                        :max="2147483647"
                        :precision="0"
                        controls-position="right" />
                </el-form-item>
                <el-form-item label="最多行数（0 表示不限）">
                    <el-input-number
                        v-model="form.maximumRows"
                        aria-label="最多行数"
                        :min="0"
                        :max="2147483647"
                        :precision="0"
                        controls-position="right" />
                </el-form-item>
                <el-form-item label="变化幅度（0 表示关闭）">
                    <el-input-number
                        v-model="form.changePercent"
                        aria-label="变化幅度"
                        :min="0"
                        :max="100"
                        :precision="0"
                        controls-position="right">
                        <template #suffix>%</template>
                    </el-input-number>
                </el-form-item>
            </el-form>
            <el-alert
                v-if="invalid || problem"
                :title="invalid || problem"
                type="error"
                :closable="false">
                <el-button
                    v-if="conflict"
                    link
                    @click="discard">
                    放弃修改并刷新
                </el-button>
            </el-alert>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { ref, computed, onMounted, onScopeDispose } from 'vue'
import {
    ElButton,
    ElAlert,
    ElTag,
    ElForm,
    ElFormItem,
    ElInputNumber,
    ElTableColumn,
    ElMessage,
} from 'element-plus'
import { OntManagementDialog, OntDataTable, usePermissions } from '@ontoaxis/ui'
import { HttpError, failureMessage } from '@ontoaxis/web'
import {
    date,
    path,
    loadQuality,
    saveQuality,
    qualityStatuses,
    type Quality,
    type QualityRule,
    type QualityReport,
} from './api'
const { id, revision } = defineProps<{ id: string; revision: number }>()
const Column = ElTableColumn<QualityReport>
const { canOperate } = usePermissions()
const editable = computed(() => canOperate(path, 'publish'))
const loading = ref(false),
    saving = ref(false),
    conflict = ref(false)
const error = ref(''),
    problem = ref('')
const data = ref<Quality>(),
    form = ref<QualityRule>()
const controller = new AbortController()
const invalid = computed(() => {
    const rule = form.value
    if (!rule) return ''
    if (
        ![rule.minimumRows, rule.maximumRows, rule.changePercent].every(
            Number.isInteger
        )
    )
        return '请填写完整的整数阈值。'
    if (rule.maximumRows && rule.maximumRows < rule.minimumRows)
        return '最多行数不能小于最少行数。'
    return ''
})
function discard() {
    form.value = undefined
    void refresh()
}
async function refresh() {
    if (loading.value || saving.value) return
    data.value = undefined
    error.value = ''
    loading.value = true
    try {
        data.value = await loadQuality(id, revision, controller.signal)
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function edit() {
    if (!data.value || !editable.value) return
    form.value = { ...data.value.rule }
    conflict.value = false
    problem.value = ''
}
async function save() {
    if (
        !form.value ||
        saving.value ||
        invalid.value ||
        conflict.value ||
        !editable.value
    )
        return
    saving.value = true
    problem.value = ''
    try {
        const saved = await saveQuality(id, form.value)
        if (controller.signal.aborted) return
        data.value = saved
        form.value = undefined
        ElMessage.success('已保存数据集 V' + revision + ' 的检查规则')
    } catch (e) {
        conflict.value = e instanceof HttpError && e.status === 409
        problem.value = conflict.value
            ? '规则已被修改，请刷新后重新核对。'
            : failureMessage(e)
    } finally {
        saving.value = false
    }
}
onMounted(refresh)
onScopeDispose(() => controller.abort())
</script>
<style scoped>
.ont-checks {
    container-type: inline-size;
    margin-top: 18px;
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    flex-wrap: wrap;
}
.ont-panels {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 264px;
    gap: 16px;
    margin-top: 12px;
}
section {
    min-width: 0;
}
aside {
    padding: 16px;
    border: 1px solid var(--el-border-color-lighter);
    border-radius: var(--el-border-radius-base);
    align-self: start;
}
dl {
    display: grid;
    grid-template-columns: 1fr auto;
    gap: 14px;
    padding-block: 14px;
    border-block: 1px solid var(--el-border-color-lighter);
}
dt,
p {
    color: var(--el-text-color-regular);
}
dd {
    margin: 0;
    text-align: right;
    font-weight: 600;
}
p {
    margin: 0 0 12px;
    line-height: 1.6;
}
.el-input-number {
    width: 100%;
}
@container (max-width:820px) {
    .ont-panels {
        grid-template-columns: minmax(0, 1fr);
    }
    aside {
        grid-row: 1;
    }
}
</style>
