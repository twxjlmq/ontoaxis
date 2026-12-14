<template>
    <el-alert
        title="页面和操作分别选择。多个菜单复用同一权限时会同时生效；目录仅用于组织，未配置的操作不会自动获得授权。"
        type="info"
        :closable="false" />
    <el-empty
        v-if="!menus.length"
        description="暂无菜单/页面目录" />
    <section
        v-for="item in ordered"
        :key="item.id"
        class="ont-menu-row"
        :style="{ paddingInlineStart: `${item.depth * 16}px` }">
        <span v-if="item.menuType !== 'PAGE'">{{ item.name }}</span>
        <el-checkbox
            v-else
            :model-value="
                item.requiredPermissions.length > 0 &&
                item.requiredPermissions.every((code) =>
                    modelValue.includes(code)
                )
            "
            :indeterminate="
                item.requiredPermissions.some((code) =>
                    modelValue.includes(code)
                ) &&
                !item.requiredPermissions.every((code) =>
                    modelValue.includes(code)
                )
            "
            :disabled="disabled || !item.requiredPermissions.length"
            @change="toggle(item.requiredPermissions, $event)">
            {{ item.name }}
        </el-checkbox>
        <div
            v-if="item.menuType === 'PAGE'"
            class="ont-menu-operations">
            <el-checkbox
                v-for="operation in item.operations"
                :key="operation.operationTypeId"
                :model-value="modelValue.includes(operation.permissionCode)"
                :disabled="
                    disabled ||
                    (!operation.enabled &&
                        !modelValue.includes(operation.permissionCode))
                "
                @change="toggle([operation.permissionCode], $event)">
                {{ operation.name }}
                <span v-if="!operation.enabled">（已停用）</span>
            </el-checkbox>
            <small v-if="!item.operations.length">未配置页面操作</small>
        </div>
    </section>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { groupMenusByParent } from '../menu/tree'
import { ElAlert, ElCheckbox, ElEmpty } from 'element-plus'
import type { AuthorizationMenu } from './api'
const props = defineProps<{
    menus: AuthorizationMenu[]
    modelValue: string[]
    disabled: boolean
}>()
const emit = defineEmits<{ 'update:modelValue': [value: string[]] }>()
const ordered = computed(() => {
    const result: (AuthorizationMenu & { depth: number })[] = [],
        visited = new Set<string>()
    const groups = groupMenusByParent(props.menus)
    function visit(parentId: string | null, depth: number) {
        for (const item of groups.get(parentId) ?? []) {
            if (visited.has(item.id)) continue
            visited.add(item.id)
            result.push({ ...item, depth })
            visit(item.id, depth + 1)
        }
    }
    visit(null, 0)
    return result
})
function toggle(codes: string[], checked: unknown) {
    const selected = new Set(props.modelValue)
    for (const code of codes) {
        if (checked) selected.add(code)
        else selected.delete(code)
    }
    emit('update:modelValue', [...selected])
}
</script>
<style scoped>
.ont-menu-operations {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 16px;
    padding: 8px 24px;
    color: var(--el-text-color-secondary);
}
.ont-menu-row {
    padding-block: 8px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
</style>
