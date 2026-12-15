/** 前端模块注册契约，属于本地装配类型。 */
export interface OntModule {
    id: string
}

export { parseDirectoryUser, type DirectoryUser } from './directory-user'
export { HttpError, requestJson, navigateToLogin, submitLogout } from './http'

export {
    record,
    string,
    boolean,
    integer,
    nullableString,
    list,
    failureMessage,
} from './validation'

export type { RequestOptions } from './http'

export {
    getIdentityDisplayName,
    getIdentityOptionLabel,
} from './identity-display'
