<template>
    <tool-picker
        v-if="relationship"
        v-model="link"
        name="关联类型"
        :read="tools.fetchLinks"
        :label="
            (r) =>
                r.definition.forwardName +
                ' · ' +
                r.sourceTypeName +
                ' → ' +
                r.targetTypeName
        " />
    <tool-picker
        v-else
        v-model="type"
        name="对象类型"
        :read="tools.listTypes"
        :size="50"
        :label="(r) => r.name + ' · ' + r.code" />
    <template v-if="type">
        <el-form label-position="top">
            <el-form-item
                v-if="can('object:set:read')"
                label="查询范围">
                <el-radio-group
                    v-model="scope"
                    aria-label="查询范围">
                    <el-radio-button value="search">关键词查询</el-radio-button>
                    <el-radio-button value="saved">
                        已保存的集合
                    </el-radio-button>
                </el-radio-group>
            </el-form-item>
            <el-form-item
                v-if="scope === 'saved'"
                label="选择集合">
                <component
                    :is="tools.SavedSetPicker"
                    :key="type.id"
                    :type-id="type.id"
                    v-model="saved" />
            </el-form-item>
            <template v-else>
                <el-form-item label="查询描述">
                    <el-input
                        v-model="phrase"
                        aria-label="查询描述"
                        :maxlength="128"
                        :placeholder="'例如，帮我查找包含北京的' + type.name"
                        @update:model-value="extract" />
                </el-form-item>
                <el-form-item label="实际检索词">
                    <el-input
                        v-model="keyword"
                        aria-label="实际检索词"
                        clearable
                        :maxlength="128"
                        placeholder="留空查询全部可见对象" />
                </el-form-item>
            </template>
        </el-form>
    </template>
    <template v-if="link">
        <el-radio-group
            v-model="endpoint"
            aria-label="限定关联对象">
            <el-radio-button value="all">不限对象</el-radio-button>
            <el-radio-button
                v-if="
                    link.definition.sourceTypeId ===
                    link.definition.targetTypeId
                "
                value="source">
                指定对象（任一端）
            </el-radio-button>
            <template v-else>
                <el-radio-button value="source">指定来源对象</el-radio-button>
                <el-radio-button value="target">指定目标对象</el-radio-button>
            </template>
        </el-radio-group>
        <tool-picker
            v-if="endpoint !== 'all'"
            :key="endpoint"
            v-model="selected"
            name="对象"
            :read="objects"
            :label="(r) => r.title + ' · ' + r.businessKey" />
    </template>
    <div
        v-if="link || type"
        class="ont-query">
        <el-button
            type="primary"
            :loading="loading"
            :disabled="
                (!!link && endpoint !== 'all' && !selected) ||
                (scope === 'saved' && !saved)
            "
            @click="loadQueryPage(1)">
            {{ link ? '查询关联' : '查询对象' }}
        </el-button>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <template v-if="result">
            <strong>
                共 {{ result.total }} 条{{ link ? '关联' : '对象' }}记录
            </strong>
            <details
                v-for="row in result.items"
                :key="row.id">
                <summary>
                    {{
                        'title' in row
                            ? row.title + ' · ' + row.businessKey
                            : row.sourceTitle +
                              ' → ' +
                              row.forwardName +
                              ' → ' +
                              row.targetTitle
                    }}
                </summary>
                <dl>
                    <template
                        v-for="(value, key) in row.properties"
                        :key="key">
                        <dt>{{ key }}</dt>
                        <dd>{{ value }}</dd>
                    </template>
                </dl>
                <small v-if="!Object.keys(row.properties).length">
                    无其他可见属性
                </small>
            </details>
            <el-pagination
                v-if="result.total > 20"
                :current-page="page"
                layout="total,prev,pager,next"
                :page-size="20"
                :total="result.total"
                @current-change="loadQueryPage" />
        </template>
    </div>
</template>
<script lang="ts" setup>
import { ref, watch, onScopeDispose } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElPagination,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    useTools,
    objectScope,
    type SavedSet,
    type Instance,
    type Link,
    type ObjectType,
    type Page,
} from './bindings'
import {
    searchObjects,
    searchLinks,
    type SearchResult,
    type Relationship,
} from './api'
import ToolPicker from './tool-picker.vue'
const props = defineProps<{ session: string; relationship: boolean }>()
const tools = useTools()
const link = ref<Link>(),
    type = ref<ObjectType>(),
    selected = ref<Instance>(),
    endpoint = ref('all')
const { can } = usePermissions()
const saved = ref<SavedSet>()
const scope = ref('search')
const phrase = ref(''),
    keyword = ref(''),
    loading = ref(false),
    error = ref('')
const result = ref<Page<SearchResult | Relationship>>()
const page = ref(1)
let active: AbortController | undefined
watch(link, () => {
    endpoint.value = 'all'
})
watch([type, link, endpoint], () => {
    scope.value = 'search'
    saved.value = undefined
    selected.value = undefined
    phrase.value = keyword.value = ''
})
watch([type, link, endpoint, selected, keyword, phrase, scope, saved], () => {
    active?.abort()
    result.value = undefined
    loading.value = false
    error.value = ''
})
function extract(value: string) {
    // 只识别明确的包含式问句，始终展示可修改的实际检索词。
    const text = value.trim().replace(/[?？。]$/, '')
    const suffix = '的' + type.value?.name
    const match = text.match(
        /^(?:请)?(?:帮我)?(?:查询|查找|搜索|查一下)?包含(.+)$/
    )
    keyword.value =
        match && text.endsWith(suffix)
            ? match[1].slice(0, -suffix.length).trim() || value
            : value
}
function objects(q: string, p: number, signal: AbortSignal) {
    const def = link.value?.definition
    if (!def) throw new Error('Missing link type')
    return tools.queryObjects(
        endpoint.value === 'source' ? def.sourceTypeId : def.targetTypeId,
        objectScope(q, p),
        signal
    )
}
async function loadQueryPage(target: number) {
    if (!type.value && !link.value) return
    if (
        scope.value === 'saved' &&
        (!can('object:set:read') ||
            !saved.value ||
            saved.value.summary.typeId !== type.value?.id)
    )
        return
    active?.abort()
    const controller = (active = new AbortController())
    result.value = undefined
    loading.value = true
    error.value = ''
    try {
        const data = link.value
            ? await searchLinks(
                  props.session,
                  link.value.id,
                  selected.value?.id || '',
                  target,
                  controller.signal
              )
            : await searchObjects(
                  props.session,
                  type.value?.id || '',
                  scope.value === 'saved' && saved.value
                      ? { ...saved.value.query, page: target, pageSize: 20 }
                      : objectScope(keyword.value, target),
                  controller.signal
              )
        if (controller.signal.aborted) return
        result.value = data
        page.value = target
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
onScopeDispose(() => active?.abort())
</script>
<style scoped>
.ont-query {
    display: grid;
    gap: 12px;
    justify-items: start;
    margin-top: 16px;
    grid-template-columns: minmax(0, 1fr);
}
details {
    width: 100%;
    padding: 8px;
    box-sizing: border-box;
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    overflow-wrap: anywhere;
}
summary {
    cursor: pointer;
}
dl {
    display: grid;
    grid-template-columns: minmax(90px, 1fr) 2fr;
    gap: 6px;
}
dt {
    color: var(--el-text-color-secondary);
}
dd {
    margin: 0;
}
</style>
