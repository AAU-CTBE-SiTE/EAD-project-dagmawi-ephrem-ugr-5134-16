-- Creates isolated databases owned by each JamBridge business service.
-- Executed automatically by the official Postgres image on first volume init.

CREATE DATABASE identity_db;
CREATE DATABASE collaboration_db;
