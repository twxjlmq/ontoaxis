import type { Permission } from '../permission'
import { reactive, ref, computed, onMounted } from 'vue'
import { useMenuCapabilities } from './use-menu-capabilities'
import { failureMessage } from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'
import {
    saveMenu,
    fetchPermissionOptions,
    fetchMenuTypeOptions,
    type MenuTypeOption,
    type Menu,
} from './api'
import {
    fetchOperationTypeOptions,
    type OperationType,
} from '../operation-type/api'
import { getMenuNodeType, type MenuNodeType } from './node-type'
export function useMenuEditor(
    props: { menu: Menu | null; menus: Menu[]; recovery?: boolean },
    onSaved: () => void
) {
    const { canManageMenu } = useMenuCapabilities(() => props.recovery === true)
    const canSave = () => canManageMenu(props.menu ? 'update' : 'create')
    const nodeType = ref<MenuNodeType>(
        props.menu ? getMenuNodeType(props.menu) : 'APPLICATION'
    )
    const menuTypeOptions = ref<MenuTypeOption[]>([])
    const nodeTypeDescription = computed(
        () =>
            menuTypeOptions.value.find(
                (option) => option.value === nodeType.value
            )?.description ?? ''
    )
    const draft = reactive<
        components['schemas']['SaveMenuVO'] & {
            operations: NonNullable<
                components['schemas']['SaveMenuVO']['operations']
            >
        }
    >({
        parentId: props.menu?.parentId ?? null,
        menuType: props.menu?.menuType ?? 'APPLICATION',
        name: props.menu?.name ?? '',
        icon: props.menu?.icon ?? 'Menu',
        sortOrder: props.menu?.sortOrder ?? 0,
        enabled: props.menu?.enabled ?? true,
        entryCode: null,
        routePath: props.menu?.routePath ?? null,
        accessPermissionCode: props.menu?.accessPermissionCode ?? null,
        operations: (props.menu?.operations ?? []).map(
            ({
                operationTypeId,
                name,
                permissionCode,
                enabled,
                sortOrder,
            }) => ({
                operationTypeId,
                name,
                permissionCode,
                enabled,
                sortOrder,
            })
        ),
    })
    const originalTypeIds = (props.menu?.operations ?? []).map(
        (item) => item.operationTypeId
    )
    const types = ref<OperationType[]>([]),
        permissions = ref<Permission[]>([]),
        loading = ref(true),
        failed = ref(false),
        busy = ref(false),
        error = ref('')
    const readPermissions = computed(() =>
        permissions.value.filter((item) => item.code.endsWith(':read'))
    )
    const menusById = computed(
        () => new Map(props.menus.map((menu) => [menu.id, menu]))
    )
    const parents = computed(() =>
        props.menus.filter(
            (item) => item.menuType !== 'PAGE' && !isDescendant(item)
        )
    )
    function isDescendant(menu: Menu) {
        const seen = new Set<string>()
        let cursor: Menu | undefined = menu
        while (cursor) {
            if (cursor.id === props.menu?.id || seen.has(cursor.id)) return true
            seen.add(cursor.id)
            cursor =
                cursor.parentId === null
                    ? undefined
                    : menusById.value.get(cursor.parentId)
        }
        return false
    }
    async function loadOptions() {
        loading.value = true
        failed.value = false
        error.value = ''
        try {
            ;[types.value, permissions.value, menuTypeOptions.value] =
                await Promise.all([
                    fetchOperationTypeOptions(),
                    fetchPermissionOptions(),
                    fetchMenuTypeOptions(),
                ])
        } catch (e) {
            failed.value = true
            error.value = failureMessage(e)
        } finally {
            loading.value = false
        }
    }
    async function save() {
        if (busy.value || loading.value || failed.value || !canSave()) return
        if (
            !draft.name.trim() ||
            (nodeType.value !== 'APPLICATION' && !draft.parentId)
        ) {
            error.value = '请填写名称并选择所属应用或目录'
            return
        }
        if (
            nodeType.value === 'PAGE' &&
            (!draft.routePath ||
                !/^\/(?!\/)[^?#\\\s]*$/.test(draft.routePath) ||
                !readPermissions.value.some(
                    (item) => item.code === draft.accessPermissionCode
                ))
        ) {
            error.value = '请填写有效站内页面路径，并选择已注册页面访问权限'
            return
        }
        if (
            nodeType.value === 'PAGE' &&
            props.menus.some(
                (item) =>
                    item.id !== props.menu?.id &&
                    item.routePath === draft.routePath
            )
        ) {
            error.value = '页面路径已被其它菜单使用'
            return
        }
        const operations = nodeType.value === 'PAGE' ? draft.operations : []
        if (
            operations.length > 50 ||
            new Set(operations.map((item) => item.operationTypeId)).size !==
                operations.length ||
            operations.some(
                (item) =>
                    !item.name.trim() ||
                    !types.value.some(
                        (type) =>
                            type.id === item.operationTypeId &&
                            (type.enabled || originalTypeIds.includes(type.id))
                    ) ||
                    !permissions.value.some(
                        (permission) => permission.code === item.permissionCode
                    )
            )
        ) {
            error.value =
                '请完整配置操作类型、名称和功能权限；同一操作类型不能重复'
            return
        }
        busy.value = true
        error.value = ''
        try {
            const body = {
                ...draft,
                name: draft.name.trim(),
                menuType: nodeType.value,
                parentId:
                    nodeType.value === 'APPLICATION' ? null : draft.parentId,
                routePath: nodeType.value === 'PAGE' ? draft.routePath : null,
                accessPermissionCode:
                    nodeType.value === 'PAGE'
                        ? draft.accessPermissionCode
                        : null,
                entryCode: null,
                operations,
            }
            await saveMenu(
                props.menu?.id ?? null,
                props.menu ? { ...body, version: props.menu.version } : body
            )
            onSaved()
        } catch (e) {
            error.value = failureMessage(e)
        } finally {
            busy.value = false
        }
    }
    onMounted(loadOptions)
    return {
        canSave,
        nodeType,
        nodeTypeDescription,
        menuTypeOptions,
        draft,
        originalTypeIds,
        types,
        permissions,
        loading,
        failed,
        busy,
        error,
        readPermissions,
        parents,
        loadOptions,
        save,
    }
}
