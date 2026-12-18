<template>
    <form
        ref="bar"
        class="ont-list-search"
        @submit.prevent="submit">
        <div
            v-for="field in fields.slice(0, visible)"
            :key="field.key"
            class="ont-search-field">
            <slot
                :field="field.key"
                :filters="filters" />
        </div>
        <div
            ref="submitBox"
            class="ont-search-action">
            <el-button
                native-type="submit"
                :loading="loading"
                :disabled="disabled">
                <template
                    v-if="!compact"
                    #icon>
                    <ont-icon name="lucide:search" />
                </template>
                搜索
            </el-button>
        </div>
        <div
            ref="moreBox"
            class="ont-search-action"
            :class="{ measure: !overflow }">
            <el-button
                :disabled="disabled"
                :type="hasHiddenValue ? 'primary' : 'default'"
                :plain="hasHiddenValue"
                @click="open">
                <template
                    v-if="!compact"
                    #icon>
                    <ont-icon name="lucide:sliders-horizontal" />
                </template>
                更多搜索
            </el-button>
        </div>
    </form>
    <ont-management-dialog
        v-if="draft"
        title="更多搜索"
        width="min(94vw, 480px)"
        @close="draft = undefined">
        <el-form
            :id="formId"
            label-position="top"
            @submit.prevent="submit">
            <el-form-item
                v-for="field in fields"
                :key="field.key"
                :label="field.label">
                <div class="ont-search-field">
                    <slot
                        :field="field.key"
                        :filters="draft" />
                </div>
            </el-form-item>
        </el-form>
        <template #footer>
            <el-button @click="draft = undefined">
                <template #icon><ont-icon name="lucide:x" /></template>
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="loading"
                :disabled="disabled"
                native-type="submit"
                :form="formId">
                <template #icon><ont-icon name="lucide:search" /></template>
                搜索
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts" generic="T extends object">
import {
    computed,
    onMounted,
    onBeforeUnmount,
    ref,
    shallowReactive,
    shallowRef,
    useTemplateRef,
    useId,
} from 'vue'
import { ElButton, ElForm, ElFormItem } from 'element-plus'
import OntIcon from '../icon.vue'
import OntManagementDialog from '../dialog/management-dialog.vue'
defineOptions({ name: 'OntListSearch' })
const props = defineProps<{
    fields: readonly { key: keyof T & string; label: string }[]
    disabled?: boolean
    loading?: boolean
}>()
const filters = defineModel<T>({ required: true })
const emit = defineEmits<{ search: [] }>()
const formId = 'ont-search-' + useId()
const draft = shallowRef<T>()
function open() {
    // 条件仅包含标量和替换式日期值，取消弹窗时直接丢弃副本。
    draft.value = shallowReactive({ ...filters.value })
}
function submit() {
    if (props.disabled || props.loading) return
    if (draft.value) {
        filters.value = draft.value
        draft.value = undefined
    }
    emit('search')
}
const bar = useTemplateRef('bar')
const submitBox = useTemplateRef('submitBox')
const moreBox = useTemplateRef('moreBox')
const visible = ref(1)
const compact = ref(false)
const hasHiddenValue = computed(() =>
    props.fields.slice(visible.value).some(({ key }) => {
        const value = filters.value[key]
        return value != null && value !== ''
    })
)
const overflow = computed(() => visible.value < props.fields.length)
let observer: ResizeObserver | undefined
onMounted(() => {
    const container = bar.value!,
        search = submitBox.value!,
        more = moreBox.value!
    function measure() {
        const style = getComputedStyle(container)
        const gap = parseFloat(style.columnGap)
        const fieldWidth = parseFloat(style.getPropertyValue('--search-width'))
        compact.value = container.clientWidth < 360
        // 首项为可伸缩的关键词输入框，日期和选择框按完整宽度计算。
        const available = container.clientWidth - search.offsetWidth - gap - 160
        const count = props.fields.length
        // 先按无“更多搜索”按钮计算，溢出后再预留按钮和间距。
        visible.value =
            available >= (count - 1) * (fieldWidth + gap)
                ? count
                : Math.max(
                      1,
                      1 +
                          Math.floor(
                              (available - more.offsetWidth - gap) /
                                  (fieldWidth + gap)
                          )
                  )
    }
    // 挂载时先确定可见项，避免首次尺寸通知中再挂载筛选器导致循环布局。
    measure()
    observer = new ResizeObserver(measure)
    for (const el of [container, search, more]) observer.observe(el)
})
onBeforeUnmount(() => observer?.disconnect())
</script>
<style scoped>
.ont-list-search {
    --search-width: 220px;
    container-type: inline-size;
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    align-items: center;
    position: relative;
    width: 100%;
    min-width: 0;
}
.ont-search-field {
    min-width: 0;
    width: 100%;
}
.ont-list-search > .ont-search-field {
    flex: 0 0 var(--search-width);
}
.ont-list-search > .ont-search-field:first-child {
    flex: 1 1 min(160px, 45%);
    max-width: 260px;
}
.ont-search-action {
    flex: none;
}
@container (width < 360px) {
    .ont-list-search > .ont-search-field:first-child {
        flex-basis: min(100px, 35%);
    }
    .ont-search-action > button {
        padding-inline: 8px;
    }
}
.measure {
    transition: none;
    position: absolute;
    visibility: hidden;
    pointer-events: none;
    left: 0;
}
</style>
