<template>
    <ont-management-dialog
        fullscreen
        class="ont-source-detail"
        :title="'数据源详情 · ' + row.name"
        :busy="busy"
        @close="emit('close')">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            show-icon
            :closable="false">
            <el-button
                link
                type="primary"
                @click="reload">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="loading"
            animated
            :rows="8" />
        <el-tabs
            v-else
            class="source-tabs"
            v-model="tab">
            <el-tab-pane
                label="概述"
                name="overview">
                <div class="source-overview">
                    <section>
                        <div class="source-stats">
                            <button
                                v-if="database"
                                type="button"
                                @click="tab = 'tables'">
                                <span>
                                    <ont-icon name="lucide:table-2" />
                                    原始表
                                </span>
                                <strong>
                                    {{ count ?? '—' }}
                                    <ont-icon name="lucide:chevron-right" />
                                </strong>
                            </button>
                            <div v-else>
                                <span>来源类型</span>
                                <strong>{{ typeName }}</strong>
                            </div>
                            <div>
                                <span>
                                    <ont-icon name="lucide:activity" />
                                    健康状态
                                </span>
                                <strong>
                                    <el-tag
                                        :type="
                                            !row.enabled || !current
                                                ? 'info'
                                                : current.success
                                                  ? 'success'
                                                  : 'danger'
                                        ">
                                        {{
                                            !row.enabled
                                                ? '已停用'
                                                : current
                                                  ? current.success
                                                      ? '正常'
                                                      : '异常'
                                                  : latest
                                                    ? '待复查'
                                                    : '未检查'
                                        }}
                                    </el-tag>
                                </strong>
                            </div>
                            <div>
                                <span>
                                    <ont-icon name="lucide:clock" />
                                    最近检查时间
                                </span>
                                <strong>
                                    {{
                                        latest
                                            ? date(latest.occurredAt)
                                            : '暂无记录'
                                    }}
                                </strong>
                            </div>
                        </div>
                        <el-card shadow="never">
                            <template #header>
                                <div class="source-bar">
                                    <h3>
                                        {{ database ? '连接摘要' : '来源摘要' }}
                                    </h3>
                                    <el-button
                                        link
                                        type="primary"
                                        @click="tab = 'config'">
                                        查看{{ configTitle }}
                                    </el-button>
                                </div>
                            </template>
                            <dl class="source-kv">
                                <dt>数据源类型</dt>
                                <dd>{{ typeName }}</dd>
                                <dt>{{ local ? '本地文档' : '来源地址' }}</dt>
                                <dd>{{ row.address || '连接配置已移除' }}</dd>
                                <template v-if="database">
                                    <dt>Trino 目录</dt>
                                    <dd>{{ row.catalog }}</dd>
                                    <dt>连接参数</dt>
                                    <dd>
                                        {{
                                            params.length
                                                ? params.length +
                                                  ' 项自定义配置'
                                                : '默认'
                                        }}
                                    </dd>
                                </template>
                                <template v-else-if="!local">
                                    <dt>授权方式</dt>
                                    <dd>{{ authLabels[row.authType] }}</dd>
                                </template>
                            </dl>
                            <div class="source-quick">
                                <el-button
                                    v-if="database"
                                    type="primary"
                                    :disabled="!available"
                                    @click="tab = 'explore'">
                                    <template #icon>
                                        <ont-icon name="lucide:compass" />
                                    </template>
                                    探索来源
                                </el-button>
                                <el-button
                                    :loading="busy"
                                    :disabled="!available"
                                    @click="probe">
                                    <template #icon>
                                        <ont-icon name="lucide:plug" />
                                    </template>
                                    测试连接
                                </el-button>
                            </div>
                            <el-alert
                                v-if="notice"
                                :type="failed ? 'error' : 'success'"
                                :title="notice"
                                show-icon
                                @close="notice = ''" />
                        </el-card>
                        <el-card shadow="never">
                            <template #header>
                                <div class="source-bar">
                                    <h3>最近变更</h3>
                                    <el-button
                                        type="primary"
                                        link
                                        @click="tab = 'logs'">
                                        查看日志
                                    </el-button>
                                </div>
                            </template>
                            <div
                                class="source-recent"
                                v-for="item in changes"
                                :key="item.id">
                                <b>{{ item.action }}</b>
                                <span>{{ item.detail }}</span>
                                <time>{{ date(item.occurredAt) }}</time>
                            </div>
                            <span v-if="!changes.length">暂无变更记录</span>
                        </el-card>
                        <el-alert
                            v-if="summaryError"
                            type="error"
                            :title="summaryError"
                            :closable="false" />
                    </section>
                    <el-card shadow="never">
                        <template #header>
                            <div class="source-bar">
                                <h3>基础信息</h3>
                                <el-button
                                    v-if="canPull && !draft"
                                    type="primary"
                                    link
                                    :disabled="busy"
                                    @click="editBasic">
                                    <template #icon>
                                        <ont-icon name="lucide:pencil" />
                                    </template>
                                    编辑
                                </el-button>
                            </div>
                        </template>
                        <el-form
                            v-if="draft"
                            label-position="top"
                            @submit.prevent="saveBasic">
                            <el-form-item
                                label="数据源名称"
                                required>
                                <el-input
                                    v-model="draft.name"
                                    maxlength="80" />
                            </el-form-item>
                            <el-form-item
                                label="用途"
                                required>
                                <el-input
                                    v-model="draft.purpose"
                                    type="textarea"
                                    :rows="4"
                                    maxlength="300"
                                    show-word-limit />
                            </el-form-item>
                            <el-alert
                                v-if="basicError"
                                type="error"
                                :title="basicError"
                                :closable="false" />
                            <div class="source-quick">
                                <el-button
                                    :disabled="busy"
                                    @click="draft = null">
                                    取消
                                </el-button>
                                <el-button
                                    type="primary"
                                    native-type="submit"
                                    :loading="busy"
                                    :disabled="
                                        !draft.name.trim() ||
                                        !draft.purpose.trim()
                                    ">
                                    保存
                                </el-button>
                            </div>
                        </el-form>
                        <dl
                            v-else
                            class="source-kv basic">
                            <dt>数据源名称</dt>
                            <dd>{{ row.name }}</dd>
                            <dt>状态</dt>
                            <dd><ont-status-tag :enabled="row.enabled" /></dd>
                            <dt>负责人</dt>
                            <dd>{{ row.owner }}</dd>
                            <dt>用途</dt>
                            <dd>{{ row.purpose }}</dd>
                        </dl>
                        <ont-record-details :record="row" />
                    </el-card>
                </div>
            </el-tab-pane>
            <el-tab-pane
                :label="configTitle"
                name="config">
                <el-card shadow="never">
                    <template #header>
                        <div class="source-bar">
                            <h3>{{ database ? '连接详情' : configTitle }}</h3>
                            <el-button
                                v-if="canPull"
                                :disabled="busy || !!draft"
                                type="primary"
                                @click="editing = true">
                                <template #icon>
                                    <ont-icon name="lucide:pencil" />
                                </template>
                                编辑{{ configTitle }}
                            </el-button>
                        </div>
                    </template>
                    <dl class="source-kv">
                        <dt>数据源类型</dt>
                        <dd>{{ typeName }}</dd>
                        <template v-if="database">
                            <dt>目录方式</dt>
                            <dd>{{ row.dynamic ? '动态创建' : '静态配置' }}</dd>
                            <dt>Trino 目录</dt>
                            <dd>{{ row.catalog }}</dd>
                            <template v-if="address">
                                <dt>主机地址</dt>
                                <dd>{{ address[1] }}</dd>
                                <dt>端口</dt>
                                <dd>{{ address[2] }}</dd>
                                <dt>
                                    {{ profile?.databaseLabel || '数据库名' }}
                                </dt>
                                <dd>{{ address[3] || '未指定' }}</dd>
                            </template>
                            <template v-else>
                                <dt>来源地址</dt>
                                <dd>{{ row.address || '连接配置已移除' }}</dd>
                            </template>
                        </template>
                        <template v-else-if="local">
                            <dt>绑定文件</dt>
                            <dd>{{ row.address }}</dd>
                            <dt>文件标识</dt>
                            <dd>{{ row.documentId }}</dd>
                        </template>
                        <template v-else>
                            <dt>请求方式</dt>
                            <dd>
                                {{
                                    row.connector === 'rest-api'
                                        ? 'HTTPS GET / POST'
                                        : 'HTTPS GET'
                                }}
                            </dd>
                            <dt>来源地址</dt>
                            <dd>{{ row.address }}</dd>
                            <dt>授权方式</dt>
                            <dd>{{ authLabels[row.authType] }}</dd>
                            <dt>响应内容</dt>
                            <dd>
                                {{
                                    row.connector === 'rest-api'
                                        ? 'JSON'
                                        : '在线文档'
                                }}
                            </dd>
                        </template>
                    </dl>
                </el-card>
                <el-card
                    v-if="database && tab === 'config'"
                    shadow="never">
                    <template #header><h3>自定义连接参数</h3></template>
                    <ont-data-table
                        :data="params"
                        row-key="name"
                        empty-text="使用默认连接参数">
                        <el-table-column
                            prop="name"
                            label="参数名"
                            min-width="140" />
                        <el-table-column
                            prop="value"
                            label="参数值"
                            min-width="150"
                            show-overflow-tooltip />
                    </ont-data-table>
                </el-card>
            </el-tab-pane>
            <el-tab-pane
                v-if="database"
                label="已添加的表"
                name="tables">
                <raw-tables
                    v-if="tab === 'tables'"
                    :source="row"
                    @changed="summary"
                    @explore="tab = 'explore'" />
            </el-tab-pane>
            <el-tab-pane
                v-if="database"
                label="探索来源"
                name="explore">
                <el-alert
                    v-if="!available"
                    type="warning"
                    title="连接已停用或移除，仍可查看已添加的表。"
                    :closable="false" />
                <source-explore
                    v-else-if="tab === 'explore'"
                    :source="row"
                    :can-pull="canPull"
                    :can-sample="canSample"
                    @added="summary"
                    @tables="tab = 'tables'" />
            </el-tab-pane>
            <el-tab-pane
                v-if="row.connector === 'rest-api'"
                label="接口管理"
                name="endpoints">
                <api-endpoints
                    v-if="tab === 'endpoints'"
                    :key="row.id + ':' + row.version"
                    @changed="summary"
                    :source="row"
                    :can-edit="canPull"
                    :can-delete="canDelete"
                    :can-execute="canSample" />
            </el-tab-pane>
            <el-tab-pane
                v-if="row.connector === 'online-document'"
                label="文档预览"
                name="preview">
                <online-document
                    v-if="tab === 'preview'"
                    :source="row"
                    :can-execute="canSample"
                    mode="preview" />
            </el-tab-pane>
            <el-tab-pane
                v-if="row.connector === 'online-document'"
                label="同步记录"
                name="syncHistory">
                <template v-if="tab === 'syncHistory'">
                    <sync-plan
                        v-if="canSample"
                        :source="row"
                        :enabled="row.enabled" />
                    <online-document
                        :source="row"
                        :can-execute="canSample"
                        mode="history" />
                </template>
            </el-tab-pane>
            <el-tab-pane
                label="日志"
                name="logs">
                <source-history
                    v-if="tab === 'logs'"
                    :source="row"
                    :database="database" />
            </el-tab-pane>
        </el-tabs>
        <source-editor
            v-if="editing"
            :types="types"
            :row="row"
            @saved="saved"
            @close="editing = false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                <template #icon><ont-icon name="lucide:arrow-left" /></template>
                返回列表
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import {
    ElTabs,
    ElTabPane,
    ElCard,
    ElAlert,
    ElButton,
    ElSkeleton,
    ElTag,
    ElForm,
    ElFormItem,
    ElInput,
    ElTableColumn,
} from 'element-plus'
import {
    OntRecordDetails,
    OntManagementDialog,
    OntIcon,
    OntStatusTag,
    OntDataTable,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    authLabels,
    resourceInfo,
    fetchRawTables,
    loadDetail,
    loadActivity,
    checkSaved,
    updateSource,
    connectionError,
    sourceDate,
    type Source,
    type SourceType,
    type Activity,
} from './api'
import ApiEndpoints from './endpoints.vue'
import OnlineDocument from './online-document.vue'
import SyncPlan from './sync-plan.vue'
import SourceEditor from './edit.vue'
import RawTables from '../raw-table/index.vue'
import SourceHistory from './history.vue'
import SourceExplore from './explore.vue'
const { source, types, startTables, canPull, canDelete, canSample } =
    defineProps<{
        source: Source
        types: SourceType[]
        startTables: boolean
        canPull: boolean
        canDelete: boolean
        canSample: boolean
    }>()
const emit = defineEmits<{ close: []; saved: [row: Source] }>()
const row = ref(source),
    tab = ref(startTables ? 'tables' : 'overview'),
    editing = ref(false),
    busy = ref(false),
    loading = ref(true),
    error = ref(''),
    summaryError = ref(''),
    notice = ref(''),
    failed = ref(false)
const profile = computed(() =>
    types.find((t) => t.connector === row.value.connector)
)
const typeName = computed(
    () => profile.value?.name || row.value.connector || '未配置'
)
const database = computed(
    () => !!row.value.catalog && !resourceInfo(row.value.connector)
)
const local = computed(() => row.value.connector === 'document')
const available = computed(() => row.value.enabled && !!row.value.connector)
const configTitle = computed(() =>
    database.value
        ? '连接参数'
        : local.value
          ? '文件管理'
          : row.value.connector === 'rest-api'
            ? '接口参数'
            : '配置参数'
)
const address = computed(() =>
    row.value.address.match(/^([^:/]+):(\d+)(?:\/(.+))?$/)
)
const params = computed(() =>
    Object.entries(row.value.parameters).map(([name, value]) => ({
        name,
        value,
    }))
)
const date = (text: string) => sourceDate.format(new Date(text))
const count = ref<number>(),
    latest = ref<Activity>(),
    changes = ref<Activity[]>([])
const current = computed(() =>
    latest.value?.sourceVersion === row.value.version ? latest.value : undefined
)
const lifetime = new AbortController()
let stats: AbortController | undefined
async function summary() {
    if (lifetime.signal.aborted) return
    stats?.abort()
    const request = (stats = new AbortController())
    const signal = request.signal
    summaryError.value = ''
    try {
        const [health, recent, tables] = await Promise.all([
            loadActivity(row.value, 'HEALTH', 1, signal, 1),
            loadActivity(row.value, 'CHANGE', 1, signal, 3),
            database.value
                ? fetchRawTables(row.value, '', 1, signal)
                : undefined,
        ])
        if (signal.aborted) return
        latest.value = health.items[0]
        changes.value = recent.items
        count.value = tables?.total
    } catch (e) {
        if (!signal.aborted) summaryError.value = failureMessage(e)
    }
}
async function reload() {
    loading.value = true
    error.value = ''
    try {
        row.value = await loadDetail(row.value, lifetime.signal)
        void summary()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function saved(updated: Source) {
    draft.value = null
    editing.value = false
    row.value = updated
    notice.value = ''
    emit('saved', updated)
    void summary()
}
const draft = ref<{ name: string; purpose: string } | null>(null)
const basicError = ref('')
function editBasic() {
    draft.value = { name: row.value.name, purpose: row.value.purpose }
    basicError.value = ''
}
async function saveBasic() {
    if (!draft.value || busy.value) return
    const name = draft.value.name.trim(),
        purpose = draft.value.purpose.trim()
    if (!name || !purpose) return
    busy.value = true
    try {
        const updatedSource = await updateSource(row.value, name, purpose)
        saved(updatedSource)
    } catch (e) {
        basicError.value = connectionError(e, row.value.connector)
    } finally {
        busy.value = false
    }
}
async function probe() {
    if (busy.value) return
    busy.value = true
    failed.value = false
    notice.value = ''
    try {
        notice.value =
            '连接成功，' + (await checkSaved(row.value, lifetime.signal))
    } catch (e) {
        failed.value = true
        notice.value = connectionError(e, row.value.connector)
    } finally {
        busy.value = false
        void summary()
    }
}
onMounted(reload)
onBeforeUnmount(() => {
    lifetime.abort()
    stats?.abort()
})
</script>
<style src="./detail.css"></style>
