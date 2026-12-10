package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.user.TicketHistoryDTO;
import com.example.project_web_cinema.dto.BookingHistoryProjection;
import com.example.project_web_cinema.dto.user.CheckoutDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.repository.TicketRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserPaymentServiceImpl implements UserPaymentService {

        @PersistenceContext
        private EntityManager entityManager;

        private final TicketRepository ticketRepository;
        private final AccountRepository accountRepository;
        private final BookingService bookingService;
        private final CheckoutService checkoutService;
        private final PaymentService paymentService;
        private final com.example.project_web_cinema.util.TicketToken ticketToken;

        @Override
        @Transactional
        public Integer processBooking(String email, Integer showtimeId, List<Integer> seatIds) {
                Account account = accountRepository.findByEmail(email)
                                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản!"));

                // Kiểm tra ghế rồi tính tổng tiền từ DB, không nhận giá từ client
                bookingService.validateSeats(showtimeId, seatIds);
                CheckoutDTO data = checkoutService.getCheckoutData(showtimeId, seatIds);
                Double total = data.getTotalPrice() != null ? data.getTotalPrice() : 0.0;

                Integer maDatVe = bookingService.createBooking(account, showtimeId, seatIds, total, null);
                paymentService.createPayment(maDatVe, "TienMat", total);
                return maDatVe;
        }

        @Override
        public List<TicketHistoryDTO> getHistory(String email) {
                List<BookingHistoryProjection> rawTickets = ticketRepository.findTicketHistoryByEmail(email);
                List<TicketHistoryDTO> list = new ArrayList<>();
                if (rawTickets != null) {
                        for (BookingHistoryProjection row : rawTickets) {
                                TicketHistoryDTO dto = toDto(row);
                                list.add(dto);
                        }
                }
                return list;
        }


        // Một dòng truy vấn chi tiết đơn -> DTO hiển thị (dùng chung cho lịch sử, trang thành công và soát vé)
        private TicketHistoryDTO toDto(BookingHistoryProjection row) {
                                TicketHistoryDTO dto = new TicketHistoryDTO();
                                dto.setMaDatVe(row.getMaDatVe());
                                dto.setNgayDat(row.getNgayDat());
                                dto.setNgayDatIso(row.getNgayDatIso());
                                dto.setTongTien(row.getTongTien());
                                dto.setTrangThai(row.getTrangThai());
                                dto.setGhiChu(row.getGhiChu());
                                dto.setMaPhim(row.getMaPhim());
                                dto.setTenPhim(row.getTenPhim());
                                dto.setPoster(row.getPoster());
                                dto.setThoiLuong(row.getThoiLuong());
                                dto.setDoTuoi(row.getDoTuoi());
                                dto.setTenRap(row.getTenRap());
                                dto.setDiaChiRap(row.getDiaChiRap());
                                dto.setTenPhong(row.getTenPhong());
                                dto.setGioBatDau(row.getGioBatDau());
                                dto.setNgayChieu(row.getNgayChieu());
                                dto.setSuatChieuIso(row.getSuatChieuIso());
                                dto.setDanhSachGhe(row.getDanhSachGhe());
                                dto.setSoVe(row.getSoVe());
                                dto.setTenKhuyenMai(row.getTenKhuyenMai());
                                dto.setPhanTramGiam(row.getPhanTramGiam());
                                dto.setMaThanhToan(row.getMaThanhToan());
                                dto.setPhuongThuc(row.getPhuongThuc());
                                dto.setTrangThaiThanhToan(row.getTrangThaiThanhToan());
                                dto.setNgayThanhToan(row.getNgayThanhToan());
                                // Đơn đã hoàn tiền: VE đã bị xóa, ghế còn ghi trong ghi chú "Ghế: A1, A2 (suất #N)"
                                if ((dto.getDanhSachGhe() == null || dto.getDanhSachGhe().isBlank()) && dto.getGhiChu() != null) {
                                        java.util.regex.Matcher m = java.util.regex.Pattern
                                                        .compile("Ghế: ([^(;]+?)(?: \\(suất #\\d+\\))?(?:;|$)")
                                                        .matcher(dto.getGhiChu());
                                        String seats = null;
                                        while (m.find()) seats = m.group(1).trim();
                                        if (seats != null && !seats.isEmpty()) {
                                                dto.setDanhSachGhe(seats);
                                                dto.setSoVe(seats.split(",\\s*").length);
                                        }
                                }
                                dto.setNgayCheckIn(row.getNgayCheckIn());
                                // Đơn đã hủy không có QR: vé không còn hiệu lực
                                if (!"Huy".equals(dto.getTrangThai())) {
                                        dto.setQrToken(ticketToken.sign(dto.getMaDatVe()));
                                        dto.setQrUrl(ticketToken.verifyUrl(dto.getMaDatVe()));
                                }
                                return dto;
        }

        @Override
        public java.util.Optional<TicketHistoryDTO> getOwnBooking(Integer orderId, String email) {
                if (orderId == null || email == null) return java.util.Optional.empty();
                return ticketRepository.findBookingDetailById(orderId)
                                .filter(r -> email.equalsIgnoreCase(r.getEmail()))
                                .map(this::toDto);
        }

        @Override
        public boolean isOrderValid(Integer orderId) {
                Number count = (Number) entityManager.createNativeQuery("SELECT COUNT(*) FROM DATVE WHERE MaDatVe = ?")
                                .setParameter(1, orderId)
                                .getSingleResult();
                return count.intValue() > 0;
        }
}