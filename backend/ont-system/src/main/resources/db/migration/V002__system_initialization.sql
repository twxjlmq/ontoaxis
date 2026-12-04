CREATE SCHEMA IF NOT EXISTS ont_system;

CREATE TABLE ont_system.initialization_state (
    id smallint PRIMARY KEY CHECK (id = 1),
    initialized boolean NOT NULL DEFAULT false,
    initialization_version integer NOT NULL DEFAULT 1 CHECK (initialization_version > 0),
    completed_at timestamp with time zone,
    CHECK ((initialized AND completed_at IS NOT NULL) OR (NOT initialized AND completed_at IS NULL))
);

INSERT INTO ont_system.initialization_state (id, initialized, initialization_version)
VALUES (1, false, 1);
