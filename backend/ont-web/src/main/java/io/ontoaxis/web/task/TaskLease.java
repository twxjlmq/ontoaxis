package io.ontoaxis.web.task;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/** 仅交给当前工作线程的执行凭据，fence 区分崩溃前后的执行批次。 */
public record TaskLease(String id, int fence, String type, String input, AuthenticatedIdentity owner) {
}
