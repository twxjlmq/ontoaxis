import { exchangeSessionHandoff, navigateToLogin } from '@ontoaxis/web'
import { rememberLoginPage } from './login-return'
import { consumeSessionHandoffToken } from './session-handoff-token'

/** 统一校验新标签页地址中的一次性令牌；无效时记录目标并进入登录入口。 */
export async function verifySessionHandoff(): Promise<boolean> {
    const token = consumeSessionHandoffToken()
    if (token === null) return true
    try {
        await exchangeSessionHandoff(token)
        return true
    } catch {
        rememberLoginPage(false)
        navigateToLogin()
        return false
    }
}
