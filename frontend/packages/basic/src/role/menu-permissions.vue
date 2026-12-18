<template>
    <el-alert
        title="页面和操作分别选择。多个菜单复用同一权限时会同时生效；目录仅用于组织，未配置的操作不会自动获得授权。"
        type="info"
        :closable="false" />
    <el-empty
        v-if="!ordered.length && !hasUnbound"
        :description="keyword ? '没有匹配的菜单或操作' : '暂无菜单/页面目录'" />
    <section
        v-for="item in ordered"
        :key="item.id"
        class="ont-menu-row"
        :style="{ paddingInlineStart: `${item.depth * 16}px` }">
        <el-button
            v-if="item.menuType === 'APPLICATION' && groups.has(item.id)"
            class="ont-application-toggle"
            text
            :aria-label="(collapsed.has(item.id) ? '展开' : '折叠') + item.name"
            :aria-expanded="!collapsed.has(item.id)"
            @click="toggleApplication(item.id)">
            <template #icon>
                <ont-icon
                    :name="
                        collapsed.has(item.id)
                            ? 'lucide:chevron-right'
                            : 'lucide:chevron-down'
                    " />
            </template>
            {{ item.name }}
        </el-button>
        <span v-else-if="item.menuType !== 'PAGE'">{{ item.name }}</span>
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
import { computed, ref, watch } from 'vue'
import { OntIcon } from '@ontoaxis/ui'
import { groupMenusByParent } from '../menu/tree'
import { ElAlert, ElButton, ElCheckbox, ElEmpty } from 'element-plus'
import type { AuthorizationMenu } from './api'
const props = defineProps<{
    menus: AuthorizationMenu[]
    keyword: string
    matchingCodes: Set<string>
    hasUnbound: boolean
    modelValue: string[]
    disabled: boolean
}>()
const emit = defineEmits<{ 'update:modelValue': [value: string[]] }>()
const groups = computed(() => groupMenusByParent(props.menus))
const collapsedApps = ref(new Set<string>())
const collapsedResults = ref(new Set<string>())
const collapsed = computed(() =>
    props.keyword ? collapsedResults.value : collapsedApps.value
)
watch(
    () => props.keyword,
    () => collapsedResults.value.clear()
)
function toggleApplication(id: string) {
    if (collapsed.value.has(id)) collapsed.value.delete(id)
    else collapsed.value.add(id)
}

// 只筛选展示行，保留命中项的应用及目录路径。授权差量始终基于完整的选择集合。
type MenuRow = AuthorizationMenu & { depth: number }
const ordered = computed(() => {
    const matches = (text: string) => text.toLowerCase().includes(props.keyword)
    function visit(
        parentId: string | null,
        depth: number,
        showAll: boolean
    ): MenuRow[] {
        const rows: MenuRow[] = []
        for (const item of groups.value.get(parentId) ?? []) {
            const matched =
                showAll ||
                matches(item.name) ||
                item.requiredPermissions.some((code) =>
                    props.matchingCodes.has(code)
                )
            const operations = matched
                ? item.operations
                : item.operations.filter(
                      (operation) =>
                          matches(operation.name) ||
                          matches(operation.operationCode) ||
                          props.matchingCodes.has(operation.permissionCode)
                  )
            const children = visit(item.id, depth + 1, matched)
            if (!matched && !operations.length && !children.length) continue
            rows.push({ ...item, operations, depth })
            if (!collapsed.value.has(item.id)) rows.push(...children)
        }
        return rows
    }
    return visit(null, 0, !props.keyword)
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
.ont-application-toggle {
    padding-inline: 0 12px;
    font-weight: 600;
    font-size: var(--el-font-size-base);
    max-width: 100%;
    white-space: normal;
    overflow-wrap: anywhere;
    height: auto;
}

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
