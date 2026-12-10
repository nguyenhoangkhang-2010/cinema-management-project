package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.account.LoaiTaiKhoan;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Hạng thành viên theo tổng chi tiêu: tổng tiền các đơn đã thanh toán (đơn hủy, hoàn tiền không tính).
 * Thường dưới ngưỡng VIP, VIP từ ngưỡng VIP, VIP Pro từ ngưỡng VIP Pro.
 * Hạng được tính lại khi rạp xác nhận nhận tiền (chỉ nâng) và khi hoàn tiền (có thể hạ).
 */
@Service
public class MembershipService {

    private static final Logger log = LoggerFactory.getLogger(MembershipService.class);

    private final long vipThreshold;
    private final long vipProThreshold;
    private final NotificationService notificationService;
    private final int vipDiscount;
    private final int vipProDiscount;

    @PersistenceContext
    private EntityManager em;

    public MembershipService(@Value("${app.member.vip-threshold:1000000}") long vipThreshold,
            @Value("${app.member.vip-pro-threshold:3000000}") long vipProThreshold,
            @Value("${app.member.vip-discount:5}") int vipDiscount,
            @Value("${app.member.vip-pro-discount:10}") int vipProDiscount,
            NotificationService notificationService) {
        this.vipDiscount = vipDiscount;
        this.vipProDiscount = vipProDiscount;
        this.vipThreshold = vipThreshold;
        this.vipProThreshold = vipProThreshold;
        this.notificationService = notificationService;
    }

    public long getVipThreshold() { return vipThreshold; }
    public long getVipProThreshold() { return vipProThreshold; }

    /** Phần trăm giảm tự động theo hạng. */
    public int discountPercent(LoaiTaiKhoan t) {
        if (t == LoaiTaiKhoan.VIP_Pro) return vipProDiscount;
        if (t == LoaiTaiKhoan.VIP) return vipDiscount;
        return 0;
    }

    /** Tiền giảm theo hạng của tài khoản cho một tổng tiền. */
    public long tierDiscount(LoaiTaiKhoan t, double amount) {
        return Math.round(amount * discountPercent(t) / 100.0);
    }

    public LoaiTaiKhoan tierFor(long spend) {
        if (spend >= vipProThreshold) return LoaiTaiKhoan.VIP_Pro;
        if (spend >= vipThreshold) return LoaiTaiKhoan.VIP;
        return LoaiTaiKhoan.Thuong;
    }

    public long totalSpend(Integer accountId) {
        Object v = em.createNativeQuery("SELECT COALESCE(SUM(TongTien), 0) FROM DATVE WHERE MaTaiKhoan = ? AND TrangThai = 'DaThanhToan'")
                .setParameter(1, accountId).getSingleResult();
        return Math.round(((Number) v).doubleValue());
    }

    public long totalSpendByEmail(String email) {
        Object v = em.createNativeQuery("SELECT COALESCE(SUM(dv.TongTien), 0) FROM DATVE dv JOIN TAIKHOAN tk ON tk.MaTaiKhoan = dv.MaTaiKhoan "
                        + "WHERE LOWER(tk.Email) = LOWER(?) AND dv.TrangThai = 'DaThanhToan'")
                .setParameter(1, email).getSingleResult();
        return Math.round(((Number) v).doubleValue());
    }

    /** Tính lại hạng của chủ đơn. allowDowngrade = false: chỉ nâng hạng. */
    @Transactional
    public void recalcForBooking(Integer bookingId, boolean allowDowngrade) {
        List<?> owner = em.createNativeQuery("SELECT MaTaiKhoan FROM DATVE WHERE MaDatVe = ?")
                .setParameter(1, bookingId).getResultList();
        if (!owner.isEmpty() && owner.get(0) != null) {
            recalc(((Number) owner.get(0)).intValue(), allowDowngrade, bookingId);
        }
    }

    @Transactional
    public void recalc(Integer accountId, boolean allowDowngrade, Integer bookingId) {
        List<?> cur = em.createNativeQuery("SELECT LoaiTaiKhoan FROM TAIKHOAN WHERE MaTaiKhoan = ?")
                .setParameter(1, accountId).getResultList();
        if (cur.isEmpty()) return;
        LoaiTaiKhoan current = parse(cur.get(0));
        LoaiTaiKhoan target = tierFor(totalSpend(accountId));
        if (target == current || (!allowDowngrade && target.ordinal() < current.ordinal())) return;

        em.createNativeQuery("UPDATE TAIKHOAN SET LoaiTaiKhoan = ? WHERE MaTaiKhoan = ?")
                .setParameter(1, target.name()).setParameter(2, accountId).executeUpdate();
        log.info("MEMBER: Tài khoản #{} đổi hạng {} -> {}", accountId, current, target);
        if (bookingId != null) {
            boolean up = target.ordinal() > current.ordinal();
            notificationService.notifyBookingOwner(bookingId, "HangThanhVien",
                    up ? "Chúc mừng, bạn đã lên hạng " + label(target) : "Hạng thành viên đổi thành " + label(target),
                    up ? "Tổng chi tiêu của bạn đã đạt mốc " + label(target) + ". Các ưu đãi dành cho hạng này đã mở cho bạn."
                       : "Tổng chi tiêu sau khi hoàn tiền không còn đạt mốc hạng cũ.",
                    "/profile");
        }
    }

    /** Khi khởi động: nâng hạng cho tài khoản đã đủ chi tiêu (không hạ hạng ai). */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void upgradeAllOnStartup() {
        @SuppressWarnings("unchecked")
        List<Object> ids = em.createNativeQuery("SELECT MaTaiKhoan FROM TAIKHOAN").getResultList();
        for (Object id : ids) {
            try {
                recalc(((Number) id).intValue(), false, null);
            } catch (Exception e) {
                log.warn("MEMBER: Không tính được hạng tài khoản #{}: {}", id, e.getMessage());
            }
        }
    }

    public static String label(LoaiTaiKhoan t) {
        return t == LoaiTaiKhoan.VIP_Pro ? "VIP Pro" : (t == LoaiTaiKhoan.VIP ? "VIP" : "Thành viên");
    }

    private static LoaiTaiKhoan parse(Object v) {
        try {
            return v == null ? LoaiTaiKhoan.Thuong : LoaiTaiKhoan.valueOf(v.toString());
        } catch (IllegalArgumentException e) {
            return LoaiTaiKhoan.Thuong;
        }
    }
}
