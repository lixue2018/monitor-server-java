-- 修复 stack 列过短导致上报 503（Data truncation: Data too long for column 'stack'）
USE fe_monitor;
ALTER TABLE monitor_report MODIFY COLUMN stack MEDIUMTEXT;
ALTER TABLE monitor_report MODIFY COLUMN message TEXT;
