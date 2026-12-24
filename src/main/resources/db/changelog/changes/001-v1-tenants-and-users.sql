--liquibase formatted sql

--changeset iam-svc-dir:001-create-schema
CREATE SCHEMA IF NOT EXISTS directory;
--rollback DROP SCHEMA directory;

--changeset iam-svc-dir:002-citext-extension
CREATE EXTENSION IF NOT EXISTS citext;
--rollback DROP EXTENSION IF EXISTS citext;

--changeset iam-svc-dir:003-create-tenants
CREATE TABLE directory.tenants (
    id          UUID PRIMARY KEY,
    name        TEXT NOT NULL,
    status      TEXT NOT NULL DEFAULT 'active',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT tenants_status_check CHECK (status IN ('active', 'suspended'))
);
--rollback DROP TABLE directory.tenants;

--changeset iam-svc-dir:004-create-users
CREATE TABLE directory.users (
    id           UUID PRIMARY KEY,
    tenant_id    UUID NOT NULL REFERENCES directory.tenants (id),
    user_name    CITEXT NOT NULL,
    email        CITEXT NOT NULL,
    display_name TEXT,
    source       TEXT NOT NULL DEFAULT 'admin',
    status       TEXT NOT NULL DEFAULT 'active',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT users_user_name_key UNIQUE (user_name),
    CONSTRAINT users_status_check CHECK (status IN ('active', 'deactivated'))
);
CREATE INDEX users_tenant_id_idx ON directory.users (tenant_id);
--rollback DROP TABLE directory.users;
