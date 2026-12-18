<template>
    <ont-management-dialog
        :title="row ? '编辑接口' : '新增接口'"
        :description="
            row
                ? '修改请求或提取规则将清除该接口的同步结果。'
                : '保存配置不会发起请求。认证信息沿用数据源授权，请勿写入路径、参数或请求体。'
        "
        width="min(94vw,720px)"
        save-text="保存"
        :busy="saving"
        :save-disabled="!name.trim() || !!warning"
        @close="emit('close')"
        @save="save">
        <el-form
            label-position="top"
            :disabled="saving"
            @submit.prevent="save">
            <div class="ont-form-grid">
                <el-form-item
                    label="接口名称"
                    required>
                    <el-input
                        v-model="name"
                        maxlength="80"
                        placeholder="例如订单查询" />
                </el-form-item>
                <el-form-item
                    label="请求方式"
                    required>
                    <el-radio-group
                        v-model="method"
                        aria-label="请求方式">
                        <el-radio-button value="GET">GET</el-radio-button>
                        <el-radio-button value="POST">POST</el-radio-button>
                    </el-radio-group>
                </el-form-item>
            </div>
            <el-form-item label="相对路径">
                <el-input
                    v-model="path"
                    maxlength="512"
                    placeholder="例如 v1/orders，留空请求来源地址本身" />
                <span class="ont-field-help">{{ address }}</span>
            </el-form-item>
            <div class="ont-endpoint-section">
                <strong>查询参数</strong>
                <el-button
                    type="primary"
                    link
                    :disabled="query.length >= 20"
                    @click="append(query)">
                    添加参数
                </el-button>
            </div>
            <div
                v-for="(item, index) in query"
                :key="item.id"
                class="ont-endpoint-pair">
                <el-form-item label="参数名">
                    <el-input
                        v-model="item.key"
                        maxlength="80"
                        placeholder="例如 pageSize" />
                </el-form-item>
                <el-form-item label="参数值">
                    <el-input
                        v-model="item.value"
                        maxlength="512"
                        placeholder="例如 20" />
                </el-form-item>
                <el-button
                    link
                    type="danger"
                    @click="query.splice(index, 1)">
                    移除
                </el-button>
            </div>
            <endpoint-pagination
                v-if="method === 'GET'"
                v-model="pagination" />
            <el-form-item
                v-if="method === 'POST'"
                label="JSON 请求体">
                <el-input
                    v-model="body"
                    type="textarea"
                    :rows="4"
                    maxlength="16384"
                    placeholder='例如 {"status":"active"}' />
            </el-form-item>
            <el-form-item label="记录路径（JSON Pointer）">
                <el-input
                    v-model="recordsPath"
                    maxlength="256"
                    placeholder="例如 /data/items，留空表示根对象或根数组" />
            </el-form-item>
            <div class="ont-endpoint-section">
                <strong>字段映射</strong>
                <el-button
                    type="primary"
                    link
                    :disabled="fields.length >= 50"
                    @click="append(fields)">
                    添加字段
                </el-button>
            </div>
            <p class="ont-field-help">
                不添加映射时保留全部字段。字段路径从单条记录开始，留空表示该记录本身。
            </p>
            <div
                v-for="(item, index) in fields"
                :key="item.id"
                class="ont-endpoint-pair">
                <el-form-item label="输出字段名">
                    <el-input
                        v-model="item.key"
                        maxlength="80"
                        placeholder="例如 用户编号" />
                </el-form-item>
                <el-form-item label="字段路径">
                    <el-input
                        v-model="item.value"
                        maxlength="256"
                        placeholder="例如 /user/id" />
                </el-form-item>
                <el-button
                    link
                    type="danger"
                    @click="fields.splice(index, 1)">
                    移除
                </el-button>
            </div>
            <el-form-item label="启用接口">
                <el-switch
                    v-model="enabled"
                    aria-label="启用接口" />
            </el-form-item>
            <el-alert
                v-if="warning || error"
                :type="warning ? 'warning' : 'error'"
                :title="warning || error"
                :closable="false"
                show-icon />
        </el-form>
        <ont-record-details
            v-if="row?.audit"
            :record="row" />
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElRadioButton,
    ElRadioGroup,
    ElSwitch,
} from 'element-plus'
import { OntRecordDetails, OntManagementDialog } from '@ontoaxis/ui'
import EndpointPagination from './endpoint-pagination.vue'
import {
    endpointError,
    saveEndpoint,
    type Endpoint,
    type EndpointPagination as Pagination,
} from './endpoint-api'
import type { Source } from './api'

const { source, row } = defineProps<{ source: Source; row?: Endpoint }>()
const emit = defineEmits<{ close: []; saved: [] }>()
type Pair = { id: number; key: string; value: string }
let sequence = 0
function pairs(input?: Record<string, string>): Pair[] {
    return Object.entries(input ?? {}).map(([key, value]) => ({
        id: sequence++,
        key,
        value,
    }))
}
function append(items: Pair[]) {
    items.push({ id: sequence++, key: '', value: '' })
}
function toRecord(items: Pair[]) {
    return Object.fromEntries(
        items.map((item) => [item.key.trim(), item.value])
    )
}
const pagination = ref<Pagination | undefined>(
    row?.rules.pagination ? { ...row.rules.pagination } : undefined
)
const sourceVersion = source.version
const name = ref(row?.name ?? ''),
    method = ref(row?.method ?? 'GET'),
    path = ref(row?.path ?? ''),
    enabled = ref(row?.enabled ?? true)
const query = ref(pairs(row?.rules.query)),
    fields = ref(pairs(row?.rules.fields))
const body = ref(row?.rules.body ?? ''),
    recordsPath = ref(row?.rules.recordsPath ?? '')
const saving = ref(false),
    error = ref('')
const address = computed(() =>
    path.value
        ? source.address.replace(/\/$/, '') + '/' + path.value
        : source.address
)
const warning = computed(() => {
    if (
        path.value &&
        path.value
            .split('/')
            .some(
                (segment) =>
                    !segment ||
                    segment === '.' ||
                    segment === '..' ||
                    /[^\p{L}\p{N}_.~-]/u.test(segment)
            )
    )
        return '请输入相对路径，无需起始斜杠，查询参数请另行添加。'
    if (
        [query.value, fields.value].some(
            (items) =>
                Object.keys(toRecord(items)).length !== items.length ||
                items.some((item) => !item.key.trim())
        )
    )
        return '参数名和输出字段名均须填写，同一组内不能重名。'
    if (
        [recordsPath.value, ...fields.value.map((item) => item.value)].some(
            (value) => value && !value.startsWith('/')
        )
    )
        return '记录路径与字段路径应以 / 开头。'
    if (method.value === 'GET' && pagination.value) {
        const {
            positionParam,
            sizeParam,
            start,
            maxPages,
            pageSize,
            nextCursorPath,
            hasMorePath,
            mode,
        } = pagination.value
        if (!positionParam || !sizeParam)
            return '请填写分页位置和每页条数的参数名。'
        const keys = [
            ...query.value.map((item) => item.key.trim()),
            positionParam,
            sizeParam,
        ].map((key) => key.toLowerCase())
        if (new Set(keys).size !== keys.length)
            return '分页参数名不能相同，也不能与查询参数名重复。'
        if (![start, maxPages, pageSize].every(Number.isInteger))
            return '请填写分页的起始位置、每页条数和页数上限。'
        if (
            mode === 'CURSOR' &&
            (!nextCursorPath?.startsWith('/') ||
                !recordsPath.value ||
                nextCursorPath === recordsPath.value ||
                nextCursorPath.startsWith(recordsPath.value + '/'))
        )
            return '请填写独立的记录数组和下一游标路径，二者均以 / 开头。'
        if (hasMorePath && !hasMorePath.startsWith('/'))
            return '更多数据标记路径应以 / 开头。'
    }
    if (method.value === 'POST' && body.value.trim()) {
        try {
            const data: unknown = JSON.parse(body.value)
            if (!data || typeof data !== 'object')
                return '请求体须为 JSON 对象或数组。'
        } catch {
            return '请求体格式不正确，请检查 JSON。'
        }
    }
    return ''
})
async function save() {
    if (saving.value || warning.value || !name.value.trim()) return
    saving.value = true
    error.value = ''
    try {
        await saveEndpoint(
            source,
            {
                sourceVersion,
                ...(row ? { version: row.version } : {}),
                name: name.value.trim(),
                method: method.value,
                path: path.value,
                enabled: enabled.value,
                rules: {
                    query: toRecord(query.value),
                    ...(method.value === 'GET' && pagination.value
                        ? { pagination: pagination.value }
                        : {}),
                    fields: toRecord(fields.value),
                    recordsPath: recordsPath.value,
                    body: method.value === 'POST' ? body.value.trim() : '',
                },
            },
            row
        )
        emit('saved')
    } catch (reason) {
        error.value = endpointError(reason)
    } finally {
        saving.value = false
    }
}
</script>
<style scoped>
.ont-endpoint-section,
.ont-endpoint-pair {
    display: flex;
    align-items: center;
    gap: 12px;
}
.ont-endpoint-section {
    justify-content: space-between;
    margin: 0 0 12px;
}
.ont-endpoint-pair > .el-form-item {
    flex: 1;
    min-width: 0;
}
.ont-field-help {
    overflow-wrap: anywhere;
    margin: 4px 0 12px;
}
</style>
