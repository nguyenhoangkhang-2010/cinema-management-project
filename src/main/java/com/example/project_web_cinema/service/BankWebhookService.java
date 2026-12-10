package com.example.project_web_cinema.service;

import com.example.project_web_cinema.service.admin.AdminPaymentService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tự xác nhận đơn chuyển khoản khi ngân hàng báo có tiền vào với nội dung "AS{mã đơn}".
 * Chỉ xác nhận khi số tiền đủ và đơn còn chờ thanh toán; các trường hợp khác ghi log để nhân viên xử lý.
 */
@Service
public class BankWebhookService {

    private static final Logger log = LoggerFactory.getLogger(BankWebhookService.class);
    private static final Pattern ORDER = Pattern.compile("AS\\s?(\\d{1,10})", Pattern.CASE_INSENSITIVE);

    private final String apiKey;
    private final AdminPaymentService adminPaymentService;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager em;

    public BankWebhookService(@Value("${app.payment.webhook-key:}") String apiKey,
            AdminPaymentService adminPaymentService, NotificationService notificationService) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.adminPaymentService = adminPaymentService;
        this.notificationService = notificationService;
    }

    public boolean isEnabled() {
        return apiKey.length() >= 16;
    }

    /** So khớp khoá trong header "Apikey {khoá}" (hoặc "Bearer {khoá}") theo thời gian hằng. */
    public boolean authorized(String header) {
        if (header == null) return false;
        String h = header.trim();
        int sp = h.indexOf(' ');
        String key = sp > 0 ? h.substring(sp + 1).trim() : h;
        return MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8), apiKey.getBytes(StandardCharsets.UTF_8));
    }

    public String handle(Map<String, Object> tx) {
        if (tx == null) return "ignored: empty";
        if (!"in".equalsIgnoreCase(String.valueOf(tx.get("transferType")))) return "ignored: not incoming";
        String content = String.valueOf(tx.getOrDefault("content", "")) + " " + String.valueOf(tx.getOrDefault("description", ""));
        Matcher m = ORDER.matcher(content);
        if (!m.find()) return "ignored: no order code";
        Integer bookingId = Integer.valueOf(m.group(1));
        double amount;
        try {
            amount = Double.parseDouble(String.valueOf(tx.get("transferAmount")));
        } catch (NumberFormatException e) {
            return "ignored: bad amount";
        }

        List<?> rows = em.createNativeQuery("SELECT TrangThai, TongTien FROM DATVE WHERE MaDatVe = ?")
                .setParameter(1, bookingId).getResultList();
        if (rows.isEmpty()) return "ignored: unknown order";
        Object[] r = (Object[]) rows.get(0);
        String status = String.valueOf(r[0]);
        double total = ((Number) r[1]).doubleValue();

        if ("DaThanhToan".equals(status)) return "ignored: already paid";
        if ("Huy".equals(status)) {
            log.warn("WEBHOOK: Nhận {} đ cho đơn #{} đã hủy, cần hoàn tiền cho khách", amount, bookingId);
            notificationService.notifyBookingOwner(bookingId, "HoanTien", "Rạp đã nhận tiền cho đơn #" + bookingId + " đã hủy",
                    "Đơn đã hủy vì quá hạn trước khi tiền về. Liên hệ quầy vé để được hoàn " + Math.round(amount) + " đ.",
                    "/user/history");
            return "late: order cancelled";
        }
        if (amount + 0.5 < total) {
            log.warn("WEBHOOK: Đơn #{} chuyển thiếu ({} / {} đ), chờ nhân viên xử lý", bookingId, amount, total);
            return "short: " + Math.round(amount) + "/" + Math.round(total);
        }
        try {
            adminPaymentService.confirmByBooking(bookingId, "webhook ngân hàng");
            log.info("WEBHOOK: Tự xác nhận đơn #{} ({} đ)", bookingId, amount);
            return "confirmed";
        } catch (RuntimeException e) {
            log.warn("WEBHOOK: Không tự xác nhận được đơn #{}: {}", bookingId, e.getMessage());
            return "failed: " + e.getMessage();
        }
    }
}
