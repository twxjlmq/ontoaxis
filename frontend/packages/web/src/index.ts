/** 前端模块注册契约，属于本地装配类型。 */
export interface OntModule {
    id: string
}

export { parseDirectoryUser, type DirectoryUser } from './directory-user'
export {
    HttpError,
    requestJson,
    requestStream,
    uploadFile,
    downloadFile,
    navigateToLogin,
    submitLogout,
} from './http'

export {
    exchangeSessionHandoff,
    fetchSessionHandoffToken,
    openInternalRouteInNewTab,
    prepareInternalRouteInNewTab,
    sessionHandoffParam,
    takeSessionHandoffToken,
    withSessionHandoffToken,
    type NewTabOptions,
    type PreparedNewTab,
} from './session-handoff'

export {
    record,
    string,
    boolean,
    integer,
    nullableString,
    parseRecordAudit,
    list,
    failureMessage,
} from './validation'

export type { RequestOptions } from './http'
export { requestKey } from './request-key'

export {
    getIdentityDisplayName,
    getIdentityOptionLabel,
} from './identity-display'
