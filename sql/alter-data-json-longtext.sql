-- 录屏 events 体积大，JSON 列可能存不下；改为 LONGTEXT（JPA ddl-auto=update 也会自动改）
ALTER TABLE monitor_report MODIFY COLUMN data_json LONGTEXT NOT NULL;
