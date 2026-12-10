package com.example.project_web_cinema.repository;

import com.example.project_web_cinema.entity.audit.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("SELECT a FROM AuditLog a WHERE (:action IS NULL OR a.hanhDong = :action) "
            + "AND (:q IS NULL OR LOWER(a.nguoiThucHien) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(a.doiTuong) LIKE LOWER(CONCAT('%', :q, '%'))) "
            + "ORDER BY a.thoiGian DESC, a.maNhatKy DESC")
    Page<AuditLog> search(@Param("action") String action, @Param("q") String q, Pageable pageable);

    @Query("SELECT DISTINCT a.hanhDong FROM AuditLog a ORDER BY a.hanhDong")
    List<String> actions();
}
