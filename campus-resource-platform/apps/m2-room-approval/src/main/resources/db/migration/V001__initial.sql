CREATE TABLE outbox_events (
 id VARCHAR(40) PRIMARY KEY, event_key VARCHAR(240) NOT NULL UNIQUE,
 target VARCHAR(20) NOT NULL, method VARCHAR(10) NOT NULL, path VARCHAR(300) NOT NULL,
 body TEXT NOT NULL, attempts INTEGER NOT NULL DEFAULT 0,
 available_at TIMESTAMP WITH TIME ZONE NOT NULL, delivered_at TIMESTAMP WITH TIME ZONE, last_error VARCHAR(500)
);
CREATE TABLE room_applications(id VARCHAR(255) PRIMARY KEY,applicant_id BIGINT,applicant_name VARCHAR(255),department VARCHAR(255),room_id BIGINT,room_name VARCHAR(255),starts_at TIMESTAMP WITH TIME ZONE,ends_at TIMESTAMP WITH TIME ZONE,reason VARCHAR(255),participants INTEGER,status VARCHAR(255),expires_at TIMESTAMP WITH TIME ZONE,created_at TIMESTAMP WITH TIME ZONE,sync_version BIGINT,sync_pending BOOLEAN,desired_active BOOLEAN,target_status VARCHAR(255),last_error VARCHAR(255));
CREATE TABLE approval_actions(id VARCHAR(255) PRIMARY KEY,application_id VARCHAR(255),actor_id BIGINT,actor_name VARCHAR(255),action VARCHAR(255),comment VARCHAR(255),created_at TIMESTAMP WITH TIME ZONE);
