package com.example.project_web_cinema.service.admin;

import com.example.project_web_cinema.dto.admin.PaymentResponseDTO;
import com.example.project_web_cinema.entity.pay.Pay;
import com.example.project_web_cinema.entity.pay.TrangThaiThanhToan;
import com.example.project_web_cinema.repository.PayRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class AdminPaymentService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.project_web_cinema.service.AuditService audit;

    private final PayRepository payRepository;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    private final com.example.project_web_cinema.service.NotificationService notificationService;
    private final com.example.project_web_cinema.service.MembershipService membershipService;
    private final com.example.project_web_cinema.service.TicketMailService ticketMailService;

    public AdminPaymentService(PayRepository payRepository,
            com.example.project_web_cinema.service.NotificationService notificationService,
            com.example.project_web_cinema.service.MembershipService membershipService,
            com.example.project_web_cinema.service.TicketMailService ticketMailService) {
        this.ticketMailService = ticketMailService;
        this.payRepository = payRepository;
        this.notificationService = notificationService;
        this.membershipService = membershipService;
    }

    /**
     * Hoàn tiền một giao dịch thành công:
     * - Giao dịch chuyển sang HoanTien, đơn đặt vé chuyển sang Huy.
     * - Danh sách ghế được ghi vào GhiChu của đơn, rồi xóa vé để ghế bán lại được
     *   (bảng VE có ràng buộc duy nhất suất chiếu + ghế).
     * - Trả lại một lượt khuyến mãi nếu đơn có dùng khuyến mãi.
     * Tiền thực tế trả cho khách (tiền mặt, ví, chuyển khoản) làm ngoài hệ thống.
     */
    @org.springframework.transaction.annotation.Transactional
    @SuppressWarnings("unchecked")
    public void refund(Integer paymentId, String adminEmail) {
        Pay pay = payRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy giao dịch #" + paymentId));
        if (pay.getTrangThai() != TrangThaiThanhToan.ThanhCong) {
            throw new RuntimeException("Chỉ hoàn tiền được giao dịch đang ở trạng thái thành công");
        }
        var booking = pay.getBookTickets();
        if (booking == null) {
            throw new RuntimeException("Giao dịch không gắn với đơn đặt vé nào");
        }
        Integer bookingId = booking.getMaDatVe();

        // Không hoàn tiền khi khách đã vào rạp hoặc suất đã bắt đầu: vé đã được dùng.
        // Trường hợp đặc biệt (sự cố kỹ thuật giữa suất...) rạp xử lý ngoài hệ thống.
        if (booking.getNgayCheckIn() != null) {
            throw new RuntimeException("Đơn #" + bookingId + " đã soát vé vào rạp, không hoàn tiền được");
        }
        Object started = em.createNativeQuery("SELECT MIN(TIMESTAMP(sc.NgayChieu, sc.GioBatDau)) <= NOW() "
                        + "FROM VE v JOIN SUATCHIEU sc ON sc.MaSuatChieu = v.MaSuatChieu WHERE v.MaDatVe = ?")
                .setParameter(1, bookingId).getSingleResult();
        if (started != null && ((Number) started).intValue() == 1) {
            throw new RuntimeException("Suất chiếu của đơn #" + bookingId + " đã bắt đầu, không hoàn tiền được");
        }

        java.util.List<Object[]> seats = em.createNativeQuery(
                "SELECT g.SoGhe, v.MaSuatChieu FROM VE v JOIN GHE g ON v.MaGhe = g.MaGhe WHERE v.MaDatVe = ? ORDER BY g.SoGhe")
                .setParameter(1, bookingId).getResultList();
        String seatList = seats.stream().map(r -> String.valueOf(r[0])).collect(java.util.stream.Collectors.joining(", "));
        Object showtime = seats.isEmpty() ? null : seats.get(0)[1];
        String note = "Hoàn tiền "
                + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                + " bởi " + adminEmail
                + (seatList.isEmpty() ? "" : ". Ghế: " + seatList + (showtime != null ? " (suất #" + showtime + ")" : ""));

        pay.setTrangThai(TrangThaiThanhToan.HoanTien);
        payRepository.save(pay);

        String oldNote = booking.getGhiChu();
        booking.setGhiChu(oldNote == null || oldNote.isBlank() ? note : oldNote + "; " + note);
        audit.logAs(adminEmail, "HOAN_TIEN", "Đơn #" + bookingId,
                "Giao dịch #" + paymentId + ", " + Math.round(pay.getSoTien() == null ? 0 : pay.getSoTien().doubleValue()) + " đ"
                        + (seatList.isEmpty() ? "" : ", ghế " + seatList));
        booking.setTrangThaiDatVe(com.example.project_web_cinema.entity.booktickets.TrangThaiDatVe.Huy);
        em.merge(booking);
        em.flush();

        em.createNativeQuery("DELETE FROM VE WHERE MaDatVe = ?").setParameter(1, bookingId).executeUpdate();
        if (booking.getPromotion() != null) {
            em.createNativeQuery("UPDATE KHUYENMAI SET SoLuong = SoLuong + 1 WHERE MaKhuyenMai = ?")
                    .setParameter(1, booking.getPromotion().getMaKhuyenMai()).executeUpdate();
        }
        notificationService.notifyBookingOwner(bookingId, "HoanTien", "Đơn #" + bookingId + " đã được hoàn tiền",
                "Đơn đã hủy" + (seatList.isEmpty() ? "" : ", ghế " + seatList + " đã mở bán lại")
                        + ". Tiền được rạp trả lại theo phương thức bạn đã thanh toán.",
                "/user/history");
        // Chi tiêu giảm: hạng có thể bị hạ
        membershipService.recalcForBooking(bookingId, true);
    }

    /**
     * Nhân viên xác nhận đã nhận tiền (đối chiếu sao kê chuyển khoản hoặc thu tiền mặt tại quầy).
     * Chỉ áp dụng cho đơn còn đang chờ: đơn đã hết hạn và bị hủy thì không xác nhận được nữa
     * (nếu khách chuyển muộn, hoàn tiền cho khách ngoài hệ thống).
     */
    @org.springframework.transaction.annotation.Transactional
    public void confirm(Integer paymentId, String adminEmail) {
        Pay pay = payRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy giao dịch #" + paymentId));
        if (pay.getTrangThai() != TrangThaiThanhToan.DangXuLy || pay.getBookTickets() == null) {
            throw new RuntimeException("Giao dịch #" + paymentId + " không còn ở trạng thái chờ xác nhận");
        }
        Integer bookingId = pay.getBookTickets().getMaDatVe();
        int n = em.createNativeQuery("UPDATE DATVE SET TrangThai = 'DaThanhToan', "
                        + "GhiChu = CONCAT_WS('; ', NULLIF(GhiChu, ''), ?) WHERE MaDatVe = ? AND TrangThai = 'ChoThanhToan'")
                .setParameter(1, "Xác nhận đã nhận tiền "
                        + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                        + " bởi " + adminEmail)
                .setParameter(2, bookingId).executeUpdate();
        if (n != 1) {
            throw new RuntimeException("Đơn #" + bookingId + " không còn chờ thanh toán (có thể đã hết hạn và bị hủy)");
        }
        em.createNativeQuery("UPDATE THANHTOAN SET TrangThai = 'ThanhCong', NgayThanhToan = NOW() WHERE MaThanhToan = ?")
                .setParameter(1, paymentId).executeUpdate();
        audit.logAs(adminEmail, "XAC_NHAN_TIEN", "Đơn #" + bookingId,
                "Giao dịch #" + paymentId + ", " + Math.round(pay.getSoTien() == null ? 0 : pay.getSoTien().doubleValue()) + " đ, "
                        + (pay.getPhuongThuc() != null ? pay.getPhuongThuc().name() : ""));
        notificationService.notifyBookingOwner(bookingId, "ThanhToan", "Đơn #" + bookingId + " đã thanh toán",
                "Rạp đã nhận tiền, vé đã có hiệu lực. Xuất trình mã QR khi vào phòng chiếu.",
                "/payment/success?orderId=" + bookingId);
        // Chi tiêu tăng: có thể lên hạng
        membershipService.recalcForBooking(bookingId, false);
        // Gửi vé điện tử qua email (nếu đã cấu hình SMTP)
        ticketMailService.sendTicket(bookingId);
    }

    public Pay findPayment(Integer paymentId) {
        return payRepository.findById(paymentId).orElse(null);
    }

    /** Xác nhận theo mã đơn (dùng ở trang soát vé khi khách trả tiền mặt tại quầy). */
    @org.springframework.transaction.annotation.Transactional
    public void confirmByBooking(Integer bookingId, String adminEmail) {
        Object id = em.createNativeQuery("SELECT MAX(MaThanhToan) FROM THANHTOAN WHERE MaDatVe = ? AND TrangThai = 'DangXuLy'")
                .setParameter(1, bookingId).getSingleResult();
        if (id == null) throw new RuntimeException("Đơn #" + bookingId + " không có giao dịch chờ xác nhận");
        confirm(((Number) id).intValue(), adminEmail);
    }

    /**
     * Hủy đơn chưa trả tiền (hết hạn, khách tự hủy hoặc nhân viên hủy): giao dịch thành ThatBai,
     * ghế được ghi vào ghi chú rồi mở bán lại, trả lại lượt khuyến mãi. Trả về false nếu đơn không còn chờ.
     */
    @org.springframework.transaction.annotation.Transactional
    @SuppressWarnings("unchecked")
    public boolean cancelPending(Integer bookingId, String reason) {
        java.util.List<Object[]> seats = em.createNativeQuery(
                "SELECT g.SoGhe, v.MaSuatChieu FROM VE v JOIN GHE g ON v.MaGhe = g.MaGhe WHERE v.MaDatVe = ? ORDER BY g.SoGhe")
                .setParameter(1, bookingId).getResultList();
        String seatList = seats.stream().map(r -> String.valueOf(r[0])).collect(java.util.stream.Collectors.joining(", "));
        Object showtime = seats.isEmpty() ? null : seats.get(0)[1];
        String note = reason + " "
                + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                + (seatList.isEmpty() ? "" : ". Ghế: " + seatList + (showtime != null ? " (suất #" + showtime + ")" : ""));
        int n = em.createNativeQuery("UPDATE DATVE SET TrangThai = 'Huy', GhiChu = CONCAT_WS('; ', NULLIF(GhiChu, ''), ?) "
                        + "WHERE MaDatVe = ? AND TrangThai = 'ChoThanhToan'")
                .setParameter(1, note).setParameter(2, bookingId).executeUpdate();
        if (n != 1) return false;
        audit.log("HUY_DON", "Đơn #" + bookingId, note);
        em.createNativeQuery("UPDATE THANHTOAN SET TrangThai = 'ThatBai' WHERE MaDatVe = ? AND TrangThai = 'DangXuLy'")
                .setParameter(1, bookingId).executeUpdate();
        em.createNativeQuery("DELETE FROM VE WHERE MaDatVe = ?").setParameter(1, bookingId).executeUpdate();
        em.createNativeQuery("UPDATE KHUYENMAI km JOIN DATVE dv ON dv.MaKhuyenMai = km.MaKhuyenMai "
                        + "SET km.SoLuong = km.SoLuong + 1 WHERE dv.MaDatVe = ?")
                .setParameter(1, bookingId).executeUpdate();
        // Khách tự hủy thì đã thấy kết quả ngay, không cần thông báo
        if (!reason.startsWith("Khách")) {
            notificationService.notifyBookingOwner(bookingId, "Huy", "Đơn #" + bookingId + " đã bị hủy",
                    (reason.startsWith("Tự hủy") ? "Đơn chưa được thanh toán đúng hạn" : "Nhân viên đã hủy đơn chưa thanh toán")
                            + (seatList.isEmpty() ? "" : ", ghế " + seatList + " đã mở bán lại")
                            + ". Nếu bạn đã chuyển tiền, liên hệ quầy vé để được hoàn tiền.",
                    "/user/history");
        }
        return true;
    }

    public Page<PaymentResponseDTO> getPayments(String statusStr, Pageable pageable) {
        TrangThaiThanhToan status = null;
        if (statusStr != null && !statusStr.isEmpty()) {
            try {
                status = TrangThaiThanhToan.valueOf(statusStr);
            } catch (Exception ignored) {
            }
        }
        return payRepository.findPaymentsWithFilters(status, pageable).map(this::convertToDTO);
    }

    private PaymentResponseDTO convertToDTO(Pay entity) {
        return PaymentResponseDTO.builder()
                .maThanhToan(entity.getMaThanhToan())
                .maDatVe(entity.getBookTickets() != null ? entity.getBookTickets().getMaDatVe() : null)
                .hoTenKhachHang(entity.getBookTickets() != null && entity.getBookTickets().getAccount() != null
                        ? entity.getBookTickets().getAccount().getHoTen()
                        : "N/A")
                .soTien(entity.getSoTien())
                .phuongThuc(entity.getPhuongThuc() != null ? entity.getPhuongThuc().name() : "N/A")
                .trangThai(entity.getTrangThai() != null ? entity.getTrangThai().name() : "N/A")
                .ngayThanhToan(entity.getNgayThanhToan())
                .build();
    }
}