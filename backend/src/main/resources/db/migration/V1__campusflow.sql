CREATE TABLE users (
 id VARCHAR(36) PRIMARY KEY, email VARCHAR(254) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, name VARCHAR(100) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK (role IN ('STUDENT','RECRUITER','OFFICER')),
 company VARCHAR(100) NOT NULL DEFAULT '', department VARCHAR(40) NOT NULL DEFAULT '',
 cgpa NUMERIC(4,2) NOT NULL DEFAULT 0 CHECK (cgpa BETWEEN 0 AND 10),
 graduation_year INTEGER NOT NULL DEFAULT 2027, backlogs INTEGER NOT NULL DEFAULT 0 CHECK(backlogs >= 0),
 skills VARCHAR(500) NOT NULL DEFAULT '', bio VARCHAR(1500) NOT NULL DEFAULT '',
 resume_url VARCHAR(1000) NOT NULL DEFAULT '', token_version INTEGER NOT NULL DEFAULT 0,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE opportunities (
 id VARCHAR(36) PRIMARY KEY, owner_id VARCHAR(36) NOT NULL REFERENCES users(id),
 title VARCHAR(120) NOT NULL, company VARCHAR(100) NOT NULL, location VARCHAR(100) NOT NULL,
 kind VARCHAR(20) NOT NULL CHECK(kind IN ('INTERNSHIP','FULL_TIME')),
 work_mode VARCHAR(20) NOT NULL CHECK(work_mode IN ('REMOTE','HYBRID','ON_SITE')),
 compensation VARCHAR(100) NOT NULL, description VARCHAR(6000) NOT NULL, skills VARCHAR(500) NOT NULL,
 min_cgpa NUMERIC(4,2) NOT NULL CHECK(min_cgpa BETWEEN 0 AND 10),
 max_backlogs INTEGER NOT NULL CHECK(max_backlogs >= 0), departments VARCHAR(500) NOT NULL,
 graduation_year INTEGER NOT NULL, deadline DATE NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','PUBLISHED','CLOSED','REJECTED')),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE applications (
 id VARCHAR(36) PRIMARY KEY, student_id VARCHAR(36) NOT NULL REFERENCES users(id),
 opportunity_id VARCHAR(36) NOT NULL REFERENCES opportunities(id),
 status VARCHAR(20) NOT NULL DEFAULT 'APPLIED' CHECK(status IN ('APPLIED','SHORTLISTED','INTERVIEW','OFFERED','ACCEPTED','REJECTED','WITHDRAWN')),
 cover_note VARCHAR(2000) NOT NULL DEFAULT '', profile_snapshot TEXT NOT NULL,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(student_id, opportunity_id)
);
CREATE TABLE application_events (
 id VARCHAR(36) PRIMARY KEY, application_id VARCHAR(36) NOT NULL REFERENCES applications(id),
 status VARCHAR(20) NOT NULL, note VARCHAR(1000) NOT NULL DEFAULT '',
 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE interviews (
 id VARCHAR(36) PRIMARY KEY, application_id VARCHAR(36) NOT NULL REFERENCES applications(id),
 scheduled_by VARCHAR(36) NOT NULL REFERENCES users(id),
 starts_at TIMESTAMP WITH TIME ZONE NOT NULL, ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
 location VARCHAR(1000) NOT NULL, note VARCHAR(1000) NOT NULL DEFAULT '',
 cancelled BOOLEAN NOT NULL DEFAULT FALSE, CHECK(ends_at > starts_at)
);
CREATE TABLE bookmarks (
 student_id VARCHAR(36) NOT NULL REFERENCES users(id),
 opportunity_id VARCHAR(36) NOT NULL REFERENCES opportunities(id),
 PRIMARY KEY(student_id, opportunity_id)
);
CREATE INDEX opportunities_search ON opportunities(status, deadline, kind);
CREATE INDEX applications_student ON applications(student_id, created_at);
CREATE INDEX applications_opportunity ON applications(opportunity_id, status);
CREATE INDEX events_application ON application_events(application_id, created_at);
CREATE INDEX interviews_time ON interviews(starts_at, ends_at);
