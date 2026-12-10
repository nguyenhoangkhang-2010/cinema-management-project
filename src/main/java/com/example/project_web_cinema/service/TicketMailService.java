package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.BookingHistoryProjection;
import com.example.project_web_cinema.repository.TicketRepository;
import com.example.project_web_cinema.util.TicketToken;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Thư vé điện tử sau khi thanh toán, và nhắc lịch chiếu trước giờ chiếu.
 * Nhắc lịch luôn tạo thông báo trong tài khoản; thư chỉ gửi khi đã cấu hình SMTP.
 */
@Service
@RequiredArgsConstructor
public class TicketMailService {

    private static final Logger log = LoggerFactory.getLogger(TicketMailService.class);

    private final MailService mailService;
    private final TicketRepository ticketRepository;
    private final TicketToken ticketToken;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager em;

    /** Gửi vé điện tử của đơn đã thanh toán. */
    public void sendTicket(Integer bookingId) {
        if (!mailService.isEnabled()) return;
        BookingHistoryProjection b = ticketRepository.findBookingDetailById(bookingId).orElse(null);
        if (b == null || b.getEmail() == null) return;
        String code = ticketToken.sign(bookingId);
        String html = mailService.layout("Vé của bạn đã sẵn sàng",
                "<p>Chào " + MailService.esc(b.getHoTen()) + ", rạp đã nhận tiền cho đơn #" + bookingId + ".</p>"
                        + facts(b)
                        + "<p>Mã vé: <b style=\"font-size:16px\">" + MailService.esc(code) + "</b><br>"
                        + "Khi vào phòng chiếu, mở mã QR trong mục Vé của tôi, hoặc đọc mã vé này cho nhân viên.</p>",
                "Mở vé của tôi", mailService.getBaseUrl() + "/payment/success?orderId=" + bookingId);
        mailService.sendAsync(b.getEmail(), "Vé xem phim " + b.getTenPhim() + " - đơn #" + bookingId, html);
    }

    private static String facts(BookingHistoryProjection b) {
        return "<table style=\"border-collapse:collapse;margin:8px 0 16px\">"
                + row("Phim", b.getTenPhim())
                + row("Suất chiếu", b.getGioBatDau() + ", " + b.getNgayChieu())
                + row("Rạp", b.getTenRap() + ", phòng " + b.getTenPhong())
                + row("Địa chỉ", b.getDiaChiRap())
                + row("Ghế", b.getDanhSachGhe())
                + "</table>";
    }

    private static String row(String k, String v) {
        return "<tr><td style=\"padding:4px 16px 4px 0;color:#6e6e73\">" + k + "</td><td style=\"padding:4px 0;font-weight:bold\">"
                + MailService.esc(v) + "</td></tr>";
    }

    /** Mỗi 5 phút: nhắc các đơn đã thanh toán có suất chiếu bắt đầu trong vòng 2 tiếng tới. */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    @Transactional
    public void remindUpcoming() {
        @SuppressWarnings("unchecked")
        List<Object> ids = em.createNativeQuery("SELECT DISTINCT dv.MaDatVe FROM DATVE dv "
                        + "JOIN VE v ON v.MaDatVe = dv.MaDatVe JOIN SUATCHIEU sc ON sc.MaSuatChieu = v.MaSuatChieu "
                        + "WHERE dv.TrangThai = 'DaThanhToan' AND dv.NgayNhacLich IS NULL AND dv.NgayCheckIn IS NULL "
                        + "AND TIMESTAMP(sc.NgayChieu, sc.GioBatDau) BETWEEN NOW() AND NOW() + INTERVAL 2 HOUR")
                .getResultList();
        for (Object o : ids) {
            Integer id = ((Number) o).intValue();
            try {
                int n = em.createNativeQuery("UPDATE DATVE SET NgayNhacLich = NOW() WHERE MaDatVe = ? AND NgayNhacLich IS NULL")
                        .setParameter(1, id).executeUpdate();
                if (n != 1) continue;
                BookingHistoryProjection b = ticketRepository.findBookingDetailById(id).orElse(null);
                if (b == null) continue;
                String when = b.getGioBatDau() + ", " + b.getNgayChieu();
                notificationService.notifyBookingOwner(id, "NhacLich", "Sắp tới giờ chiếu " + b.getTenPhim(),
                        "Suất " + when + " tại " + b.getTenRap() + ", phòng " + b.getTenPhong() + ", ghế " + b.getDanhSachGhe()
                                + ". Nhớ đến sớm vài phút để soát vé.",
                        "/payment/success?orderId=" + id);
                if (mailService.isEnabled() && b.getEmail() != null) {
                    mailService.sendAsync(b.getEmail(), "Nhắc lịch: " + b.getTenPhim() + " lúc " + when,
                            mailService.layout("Sắp tới giờ chiếu",
                                    "<p>Chào " + MailService.esc(b.getHoTen()) + ", suất chiếu của bạn sắp bắt đầu.</p>" + facts(b)
                                            + "<p>Nhớ đến sớm vài phút để soát vé.</p>",
                                    "Mở vé của tôi", mailService.getBaseUrl() + "/payment/success?orderId=" + id));
                }
            } catch (Exception e) {
                log.warn("REMIND: Không nhắc được đơn #{}: {}", id, e.getMessage());
            }
        }
    }
}
