/** 身份展示所需的最小字段，不参与身份关联或权限判定。 */
interface IdentityDisplay {
    username?: string | null
    displayName?: string | null
}

/** 姓名或昵称优先，依次回退登录用户名及未知用户。 */
export function getIdentityDisplayName(identity: IdentityDisplay): string {
    return (
        identity.displayName?.trim() || identity.username?.trim() || '未知用户'
    )
}

/** 授权选择时同时展示用户名，便于区分同名用户。 */
export function getIdentityOptionLabel(identity: IdentityDisplay): string {
    const name = getIdentityDisplayName(identity)
    const username = identity.username?.trim()
    return username && username !== name ? `${name}（${username}）` : name
}
