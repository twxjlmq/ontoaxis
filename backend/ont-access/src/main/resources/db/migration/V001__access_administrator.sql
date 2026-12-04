CREATE SCHEMA IF NOT EXISTS ont_access;

CREATE TABLE ont_access.administrator_grant (
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    granted_at timestamp with time zone NOT NULL,
    PRIMARY KEY (issuer, subject)
);

CREATE TABLE ont_access.security_audit_event (
    id uuid PRIMARY KEY,
    event_type varchar(64) NOT NULL,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    occurred_at timestamp with time zone NOT NULL
);
