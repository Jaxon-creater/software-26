CREATE TABLE outbox_events (
 id VARCHAR(40) PRIMARY KEY, event_key VARCHAR(240) NOT NULL UNIQUE,
 target VARCHAR(20) NOT NULL, method VARCHAR(10) NOT NULL, path VARCHAR(300) NOT NULL,
 body TEXT NOT NULL, attempts INTEGER NOT NULL DEFAULT 0,
 available_at TIMESTAMP WITH TIME ZONE NOT NULL, delivered_at TIMESTAMP WITH TIME ZONE, last_error VARCHAR(500)
);
CREATE TABLE repair_tickets(id VARCHAR(255) PRIMARY KEY,reporter_id BIGINT,reporter_name VARCHAR(255),room_id BIGINT,room_name VARCHAR(255),category VARCHAR(255),description VARCHAR(255),status VARCHAR(255),assigned_to BIGINT,assigned_name VARCHAR(255),due_at TIMESTAMP WITH TIME ZONE,created_at TIMESTAMP WITH TIME ZONE,maintenance_at TIMESTAMP WITH TIME ZONE,completed_at TIMESTAMP WITH TIME ZONE,work_note VARCHAR(255),acceptance_note VARCHAR(255),rating INTEGER,escalated BOOLEAN,sync_version BIGINT,sync_pending BOOLEAN,desired_active BOOLEAN,target_status VARCHAR(255),last_error VARCHAR(255));
CREATE TABLE ticket_events(id VARCHAR(255) PRIMARY KEY,ticket_id VARCHAR(255),actor_id BIGINT,action VARCHAR(255),detail VARCHAR(255),created_at TIMESTAMP WITH TIME ZONE);
