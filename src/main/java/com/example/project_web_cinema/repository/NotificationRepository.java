package com.example.project_web_cinema.repository;

import com.example.project_web_cinema.entity.notification.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    @Query("SELECT n FROM Notification n WHERE LOWER(n.account.email) = LOWER(:email) ORDER BY n.ngayTao DESC, n.maThongBao DESC")
    Page<Notification> findByEmail(@Param("email") String email, Pageable pageable);

    @Query("SELECT COUNT(n) FROM Notification n WHERE LOWER(n.account.email) = LOWER(:email) AND n.daDoc = false")
    long countUnread(@Param("email") String email);

    @Query("SELECT n FROM Notification n WHERE n.maThongBao = :id AND LOWER(n.account.email) = LOWER(:email)")
    Optional<Notification> findOwn(@Param("id") Integer id, @Param("email") String email);

    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.daDoc = true WHERE n.daDoc = false AND n.account.maTaiKhoan = "
            + "(SELECT a.maTaiKhoan FROM Account a WHERE LOWER(a.email) = LOWER(:email))")
    int markAllRead(@Param("email") String email);
}
