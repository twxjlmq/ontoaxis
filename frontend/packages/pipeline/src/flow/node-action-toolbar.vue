<template>
    <el-popover
        virtual-triggering
        :virtual-ref="selection"
        :visible="true"
        :teleported="false"
        placement="right"
        :fallback-placements="['left']"
        :offset="10"
        :width="96"
        :popper-style="{ minWidth: '0', padding: '4px' }"
        show-arrow>
        <slot />
    </el-popover>
</template>
<script setup lang="ts">
import { ElPopover } from 'element-plus'
import { useVueFlow } from '@xyflow/vue'

const { ids } = defineProps<{ ids: string[] }>()
const { viewport, getNodesBounds, flowToScreenPosition } = useVueFlow()

// 仅以选区作为 Popover 的锚点，画布平移、缩放和拖动时同步更新屏幕坐标。
const selection = {
    getBoundingClientRect() {
        const bounds = getNodesBounds(ids)
        const { x, y } = flowToScreenPosition(bounds)
        const { zoom } = viewport.value
        return new DOMRect(x, y, bounds.width * zoom, bounds.height * zoom)
    },
}
</script>
