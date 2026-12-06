-- TriageFlow AI Database Schema (PostgreSQL 16 + pgvector)

CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 1. Users table (supports standard login & demo role switcher)
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'TSE')),
    display_name VARCHAR(64),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- 2. Knowledge base documents table (Markdown metadata)
CREATE TABLE IF NOT EXISTS kb_document (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    tags VARCHAR(255),
    content_md TEXT NOT NULL,
    chunk_count INT DEFAULT 0,
    source_ticket_id BIGINT,
    created_by VARCHAR(64),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- 3. Spring AI PgVectorStore standard vector table (1024 dims for BAAI/bge-m3)
CREATE TABLE IF NOT EXISTS vector_store (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    content TEXT,
    metadata JSONB,
    embedding VECTOR(1024)
);

CREATE INDEX IF NOT EXISTS idx_vector_store_embedding ON vector_store
USING HNSW (embedding vector_cosine_ops);

-- 4. Triage diagnosis tickets table
CREATE TABLE IF NOT EXISTS triage_ticket (
    id BIGSERIAL PRIMARY KEY,
    ticket_no VARCHAR(32) NOT NULL UNIQUE,
    customer_issue TEXT NOT NULL,
    raw_log_summary TEXT,
    pii_masked_count INT DEFAULT 0,
    extracted_trace_ids JSONB,
    matched_kb_docs JSONB,
    rd_brief_json JSONB,
    customer_email_en TEXT,
    email_tone VARCHAR(20) DEFAULT 'FORMAL',
    feedback_status VARCHAR(20) DEFAULT 'NONE',
    promoted_to_kb BOOLEAN DEFAULT FALSE,
    created_by VARCHAR(64) DEFAULT 'guest',
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- Seed demo accounts (password: "demo1234", BCrypt hash)
INSERT INTO sys_user (username, password_hash, role, display_name)
VALUES
    ('admin', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'ADMIN', 'Demo Admin'),
    ('tse',   '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'TSE',   'Demo TSE')
ON CONFLICT (username) DO NOTHING;
