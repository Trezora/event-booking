CREATE TABLE users
(
    id                 UUID         NOT NULL,
    email              VARCHAR(320) NOT NULL,
    password_hash      VARCHAR(255),
    display_name       VARCHAR(100) NOT NULL,
    auth_provider      VARCHAR(20)  NOT NULL DEFAULT 'LOCAL',
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    email_verified_at  TIMESTAMP WITH TIME ZONE,
    last_login_at      TIMESTAMP WITH TIME ZONE,
    failed_login_count INT          NOT NULL DEFAULT 0,
    locked_until       TIMESTAMP WITH TIME ZONE,
    version            BIGINT       NOT NULL DEFAULT 0,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT chk_users_auth_provider CHECK (auth_provider IN ('LOCAL', 'GOOGLE')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED')),
    CONSTRAINT chk_users_local_has_password
        CHECK (auth_provider <> 'LOCAL' OR password_hash IS NOT NULL),
    CONSTRAINT chk_users_failed_login_count CHECK (failed_login_count >= 0)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));

CREATE TABLE user_roles
(
    user_id    UUID        NOT NULL,
    role       VARCHAR(20) NOT NULL,
    granted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_user_roles_role CHECK (role IN ('ATTENDEE', 'ORGANIZER', 'ADMIN'))
);