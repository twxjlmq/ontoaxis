import { takeSessionHandoffToken } from '@ontoaxis/web'

let pending: string | null | undefined

/** 在路由历史捕获地址前移除一次性令牌，避免校验后被恢复回地址。 */
export function stripSessionHandoffToken(): void {
    if (pending === undefined) pending = takeSessionHandoffToken()
}

/** 取出已从地址移除的令牌；只返回一次，未提前移除时从当前地址读取。 */
export function consumeSessionHandoffToken(): string | null {
    const token = pending === undefined ? takeSessionHandoffToken() : pending
    pending = null
    return token
}
