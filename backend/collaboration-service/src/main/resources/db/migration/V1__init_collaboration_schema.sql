-- JamBridge Collaboration Service — Initial Schema (V1)
-- Owned exclusively by collaboration-service (collaboration_db).
-- User references are stored as UUIDs only (no cross-database foreign keys).

CREATE TABLE opportunities (
    id                 UUID                     PRIMARY KEY,
    creator_id         UUID                     NOT NULL,
    title              VARCHAR(160)             NOT NULL,
    description        TEXT,
    genre              VARCHAR(80),
    experience_level   VARCHAR(32)              NOT NULL,
    collaboration_mode VARCHAR(32)              NOT NULL,
    city               VARCHAR(120),
    country            VARCHAR(120),
    status             VARCHAR(32)              NOT NULL,
    deadline           TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_opportunities_experience CHECK (
        experience_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'PROFESSIONAL')
    ),
    CONSTRAINT chk_opportunities_mode CHECK (
        collaboration_mode IN ('REMOTE', 'ONSITE', 'HYBRID')
    ),
    CONSTRAINT chk_opportunities_status CHECK (
        status IN ('DRAFT', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'EXPIRED')
    )
);

CREATE TABLE opportunity_role_requirements (
    id               UUID        PRIMARY KEY,
    opportunity_id   UUID        NOT NULL,
    musical_role     VARCHAR(80) NOT NULL,
    open_positions   INT         NOT NULL,
    filled_positions INT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_opp_role_req UNIQUE (opportunity_id, musical_role),
    CONSTRAINT fk_opp_role_req_opportunity FOREIGN KEY (opportunity_id)
        REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT chk_opp_role_open_positive CHECK (open_positions > 0),
    CONSTRAINT chk_opp_role_filled_bounds CHECK (
        filled_positions >= 0 AND filled_positions <= open_positions
    )
);

CREATE TABLE applications (
    id                  UUID                     PRIMARY KEY,
    opportunity_id      UUID                     NOT NULL,
    role_requirement_id UUID                     NOT NULL,
    applicant_id        UUID                     NOT NULL,
    message             TEXT,
    status              VARCHAR(32)              NOT NULL,
    decided_by          UUID,
    decided_at          TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_applications_opp_applicant UNIQUE (opportunity_id, applicant_id),
    CONSTRAINT fk_applications_opportunity FOREIGN KEY (opportunity_id)
        REFERENCES opportunities (id) ON DELETE CASCADE,
    CONSTRAINT fk_applications_role_req FOREIGN KEY (role_requirement_id)
        REFERENCES opportunity_role_requirements (id) ON DELETE RESTRICT,
    CONSTRAINT chk_applications_status CHECK (
        status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')
    )
);

CREATE TABLE projects (
    id             UUID                     PRIMARY KEY,
    opportunity_id UUID                     NOT NULL,
    owner_id       UUID                     NOT NULL,
    title          VARCHAR(160)             NOT NULL,
    description    TEXT,
    visibility     VARCHAR(32)              NOT NULL,
    status         VARCHAR(32)              NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_projects_opportunity UNIQUE (opportunity_id),
    CONSTRAINT fk_projects_opportunity FOREIGN KEY (opportunity_id)
        REFERENCES opportunities (id) ON DELETE RESTRICT,
    CONSTRAINT chk_projects_visibility CHECK (
        visibility IN ('PUBLIC', 'PRIVATE', 'INVITATION_ONLY')
    ),
    CONSTRAINT chk_projects_status CHECK (
        status IN ('ACTIVE', 'COMPLETED', 'CANCELLED')
    )
);

CREATE TABLE project_members (
    id           UUID                     PRIMARY KEY,
    project_id   UUID                     NOT NULL,
    user_id      UUID                     NOT NULL,
    member_role  VARCHAR(32)              NOT NULL,
    musical_role VARCHAR(80),
    joined_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id)
        REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT chk_project_members_role CHECK (
        member_role IN ('OWNER', 'MEMBER')
    )
);

CREATE TABLE project_tasks (
    id          UUID                     PRIMARY KEY,
    project_id  UUID                     NOT NULL,
    title       VARCHAR(180)             NOT NULL,
    description TEXT,
    status      VARCHAR(32)              NOT NULL,
    assignee_id UUID,
    created_by  UUID                     NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_project_tasks_project FOREIGN KEY (project_id)
        REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT chk_project_tasks_status CHECK (
        status IN ('TODO', 'IN_PROGRESS', 'DONE')
    )
);

CREATE TABLE notifications (
    id             UUID                     PRIMARY KEY,
    recipient_id   UUID                     NOT NULL,
    type           VARCHAR(64)              NOT NULL,
    title          VARCHAR(160)             NOT NULL,
    message        TEXT                     NOT NULL,
    reference_type VARCHAR(50),
    reference_id   UUID,
    is_read        BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Indexes for discovery filtering, recruitment queues, project workspaces, and unread notifications.
CREATE INDEX idx_opportunities_creator ON opportunities (creator_id);
CREATE INDEX idx_opportunities_status ON opportunities (status);
CREATE INDEX idx_opportunities_exp_mode ON opportunities (experience_level, collaboration_mode);
CREATE INDEX idx_opportunities_location ON opportunities (country, city);
CREATE INDEX idx_opportunities_genre ON opportunities (genre);
CREATE INDEX idx_opportunities_deadline ON opportunities (deadline);

CREATE INDEX idx_opp_role_req_role ON opportunity_role_requirements (musical_role);

CREATE INDEX idx_applications_applicant ON applications (applicant_id);
CREATE INDEX idx_applications_opp_status ON applications (opportunity_id, status);

CREATE INDEX idx_projects_owner ON projects (owner_id);
CREATE INDEX idx_project_members_user ON project_members (user_id);
CREATE INDEX idx_project_tasks_project_status ON project_tasks (project_id, status);
CREATE INDEX idx_project_tasks_assignee ON project_tasks (assignee_id);

CREATE INDEX idx_notifications_recipient_read_created ON notifications (recipient_id, is_read, created_at);
