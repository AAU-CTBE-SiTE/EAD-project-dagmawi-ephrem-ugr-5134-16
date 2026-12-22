-- JamBridge Identity Service — Initial Schema (V1)
-- Owned exclusively by identity-service (identity_db).

CREATE TABLE roles (
    id          UUID         PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL,
    CONSTRAINT uq_roles_name UNIQUE (name)
);

CREATE TABLE users (
    id            UUID          PRIMARY KEY,
    email         VARCHAR(255)  NOT NULL,
    password_hash VARCHAR(255)  NOT NULL,
    enabled       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
);

CREATE TABLE musician_profiles (
    id                 UUID          PRIMARY KEY,
    user_id            UUID          NOT NULL,
    display_name       VARCHAR(120)  NOT NULL,
    bio                TEXT,
    experience_level   VARCHAR(32)   NOT NULL,
    collaboration_mode VARCHAR(32)   NOT NULL,
    city               VARCHAR(120),
    country            VARCHAR(120),
    discoverable       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_musician_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_musician_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_musician_profiles_experience CHECK (
        experience_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'PROFESSIONAL')
    ),
    CONSTRAINT chk_musician_profiles_mode CHECK (
        collaboration_mode IN ('REMOTE', 'ONSITE', 'HYBRID')
    )
);

-- Normalized multi-value attribute tables for musician discovery filtering.
CREATE TABLE profile_musical_roles (
    profile_id   UUID         NOT NULL,
    musical_role VARCHAR(80)  NOT NULL,
    CONSTRAINT pk_profile_musical_roles PRIMARY KEY (profile_id, musical_role),
    CONSTRAINT fk_profile_musical_roles_profile FOREIGN KEY (profile_id) REFERENCES musician_profiles (id) ON DELETE CASCADE
);

CREATE TABLE profile_genres (
    profile_id UUID         NOT NULL,
    genre      VARCHAR(80)  NOT NULL,
    CONSTRAINT pk_profile_genres PRIMARY KEY (profile_id, genre),
    CONSTRAINT fk_profile_genres_profile FOREIGN KEY (profile_id) REFERENCES musician_profiles (id) ON DELETE CASCADE
);

CREATE TABLE profile_skills (
    profile_id UUID          NOT NULL,
    skill      VARCHAR(100)  NOT NULL,
    CONSTRAINT pk_profile_skills PRIMARY KEY (profile_id, skill),
    CONSTRAINT fk_profile_skills_profile FOREIGN KEY (profile_id) REFERENCES musician_profiles (id) ON DELETE CASCADE
);

-- Indexes supporting authentication lookups and paginated musician discovery filters.
CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);
CREATE INDEX idx_musician_profiles_discoverable ON musician_profiles (discoverable);
CREATE INDEX idx_musician_profiles_experience_mode ON musician_profiles (experience_level, collaboration_mode);
CREATE INDEX idx_musician_profiles_location ON musician_profiles (country, city);
CREATE INDEX idx_profile_musical_roles_role ON profile_musical_roles (musical_role);
CREATE INDEX idx_profile_genres_genre ON profile_genres (genre);
CREATE INDEX idx_profile_skills_skill ON profile_skills (skill);

-- Seed baseline authorization roles with deterministic UUIDs.
INSERT INTO roles (id, name) VALUES
    ('00000000-0000-0000-0000-000000000001', 'ROLE_USER'),
    ('00000000-0000-0000-0000-000000000002', 'ROLE_ADMIN');
