package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.notification.Notification;
import com.example.project_web_cinema.repository.NotificationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Thông báo trong tài khoản. Được ghi cùng giao dịch với sự kiện gây ra nó
 * (đặt vé, xác nhận tiền, hủy, hoàn tiền, soát vé), nên không có thông báo cho việc không xảy ra.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;

    @PersistenceContext
    private EntityManager em;

    /** Gửi thông báo tới chủ đơn đặt vé. */
    @Transactional
    public void notifyBookingOwner(Integer bookingId, String loai, String tieuDe, String noiDung, String duongDan) {
        List<?> owner = em.createNativeQuery("SELECT MaTaiKhoan FROM DATVE WHERE MaDatVe = ?")
                .setParameter(1, bookingId).getResultList();
        if (owner.isEmpty() || owner.get(0) == null) {
            log.warn("NOTIFY: Không tìm thấy chủ đơn #{}", bookingId);
            return;
        }
        Notification n = new Notification();
        n.setAccount(em.getReference(com.example.project_web_cinema.entity.account.Account.class,
                ((Number) owner.get(0)).intValue()));
        n.setLoai(loai);
        n.setTieuDe(cut(tieuDe, 150));
        n.setNoiDung(cut(noiDung, 500));
        n.setDuongDan(duongDan != null && duongDan.startsWith("/") ? duongDan : null);
        n.setNgayTao(LocalDateTime.now());
        n.setDaDoc(false);
        repository.save(n);
    }

    public Page<Notification> list(String email, int page, int size) {
        return repository.findByEmail(email, PageRequest.of(Math.max(page, 0), size));
    }

    public long countUnread(String email) {
        return repository.countUnread(email);
    }

    /** Đánh dấu đã đọc và trả về đường dẫn để mở; null nếu thông báo không thuộc tài khoản này. */
    @Transactional
    public String open(Integer id, String email) {
        return repository.findOwn(id, email).map(n -> {
            n.setDaDoc(true);
            return n.getDuongDan() != null ? n.getDuongDan() : "/notifications";
        }).orElse(null);
    }

    @Transactional
    public int markAllRead(String email) {
        return repository.markAllRead(email);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
