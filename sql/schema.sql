-- MonitorX MySQL 初始化（也可由 JPA ddl-auto=update 自动建表）
CREATE DATABASE IF NOT EXISTS fe_monitor DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE fe_monitor;

CREATE TABLE IF NOT EXISTS monitor_project (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apikey VARCHAR(128) NOT NULL,
    name VARCHAR(255),
    report_count BIGINT NOT NULL DEFAULT 0,
    last_report_at DATETIME(3),
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_apikey (apikey)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS monitor_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apikey VARCHAR(128),
    type VARCHAR(64) NOT NULL,
    category VARCHAR(128),
    status VARCHAR(64),
    message TEXT,
    stack MEDIUMTEXT,
    file_name VARCHAR(512),
    line_num INT,
    column_num INT,
    url VARCHAR(2048),
    user_agent VARCHAR(1024),
    user_id VARCHAR(128),
    page_url VARCHAR(2048),
    record_screen_id VARCHAR(128),
    error_uid VARCHAR(128),
    ext_json JSON,
    breadcrumbs_json JSON,
    data_json JSON NOT NULL,
    ts BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY idx_apikey_type_ts (apikey, type, ts),
    KEY idx_record_screen (record_screen_id),
    KEY idx_user_id (user_id),
    KEY idx_error_uid (error_uid),
    KEY idx_ts (ts)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
