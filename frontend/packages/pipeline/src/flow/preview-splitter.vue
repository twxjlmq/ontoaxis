<template>
    <div
        ref="container"
        class="ont-split-view"
        :style="{ minHeight: minCanvas + minHeight + 'px' }">
        <el-splitter
            layout="vertical"
            @resize-end="rememberHeight">
            <el-splitter-panel
                :style="{ minHeight: minCanvas + 'px' }"
                :min="minCanvas"
                :size="height ? height - previewHeight : undefined">
                <slot v-if="height" />
            </el-splitter-panel>
            <el-splitter-panel
                v-if="visible"
                :size="height ? previewHeight : undefined"
                :min="minHeight"
                max="65%"
                :resizable="expanded">
                <slot name="preview" />
            </el-splitter-panel>
        </el-splitter>
    </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue'
import { ElSplitter, ElSplitterPanel } from 'element-plus'

const { expanded, visible } = defineProps<{
    expanded: boolean
    visible: boolean
}>()
const container = useTemplateRef('container')
const minCanvas = 204
const minPreview = 180
const collapsed = 48
const height = ref(0)
const preferred = ref(240)
const minHeight = computed(() =>
    !visible ? 0 : expanded ? minPreview : collapsed
)
// 只观察外框。窗口缩小后再放大时恢复用户设置的预览高度。
const previewHeight = computed(() => {
    if (!visible || !height.value) return 0
    if (!expanded) return collapsed
    return Math.min(
        preferred.value,
        height.value - minCanvas,
        Math.floor(height.value * 0.65)
    )
})
function rememberHeight(_index: number, sizes: number[]) {
    preferred.value = Math.max(minPreview, Math.round(sizes[1]))
}
const observer = new ResizeObserver(([entry]) => {
    height.value = entry.contentRect.height
})
onMounted(() => {
    if (container.value) observer.observe(container.value)
})
onBeforeUnmount(() => observer.disconnect())
</script>
<style scoped>
.ont-split-view {
    flex: 1 1 0;
    min-width: 0;
}
</style>
