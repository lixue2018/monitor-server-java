package com.monitorx.server.repository;

import com.monitorx.server.entity.MonitorProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 监控项目表 {@code monitor_project} 的数据访问接口。
 */
public interface MonitorProjectRepository extends JpaRepository<MonitorProject, Long> {

    /** 按 apikey 查找唯一项目记录 */
    Optional<MonitorProject> findByApikey(String apikey);
}
