package com.monitorx.server.repository;

import com.monitorx.server.entity.MonitorReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 监控上报表 {@code monitor_report} 的数据访问接口。
 * 支持 JPA Specification 动态查询及若干统计、录屏、批量删除原生/JPQL 方法。
 */
public interface MonitorReportRepository extends JpaRepository<MonitorReport, Long>, JpaSpecificationExecutor<MonitorReport> {

    /** 统计指定 type 列表内的总条数 */
    @Query("SELECT COUNT(r) FROM MonitorReport r WHERE r.type IN :types")
    long countByTypes(@Param("types") List<String> types);

    /** 统计某 apikey 下指定 type 列表内的条数 */
    @Query("SELECT COUNT(r) FROM MonitorReport r WHERE r.apikey = :apikey AND r.type IN :types")
    long countByApikeyAndTypes(@Param("apikey") String apikey, @Param("types") List<String> types);

    /** 统计非空 apikey 的去重项目数 */
    @Query("SELECT COUNT(DISTINCT r.apikey) FROM MonitorReport r WHERE r.apikey IS NOT NULL AND r.apikey <> ''")
    long countDistinctApikey();

    /** 按录屏 ID 列精确查询 */
    List<MonitorReport> findByRecordScreenId(String recordScreenId);

    /**
     * 按录屏 ID 灵活查询：匹配列 record_screen_id 或 data_json 内 $.recordScreenId，最多 500 条。
     */
    @Query(value = "SELECT * FROM monitor_report WHERE record_screen_id = :id OR JSON_UNQUOTE(JSON_EXTRACT(data_json, '$.recordScreenId')) = :id LIMIT 500", nativeQuery = true)
    List<MonitorReport> findByRecordScreenIdFlexible(@Param("id") String id);

    /** 按主键列表批量删除 */
    @Modifying
    @Query("DELETE FROM MonitorReport r WHERE r.id IN :ids")
    int deleteByIds(@Param("ids") List<Long> ids);

    /** 排除指定 type 后分页查询（按 ts 倒序，供部分旧逻辑） */
    Page<MonitorReport> findByTypeNotInOrderByTsDesc(List<String> types, Pageable pageable);
}
