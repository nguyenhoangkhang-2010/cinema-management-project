package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.CheckoutSessionDTO;
import com.example.project_web_cinema.dto.user.CheckoutDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.account.LoaiTaiKhoan;
import com.example.project_web_cinema.entity.promotion.Promotion;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.repository.BookingPromotionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BookingPromotionService {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private MembershipService membershipService;

    @Autowired
    private BookingPromotionRepository promotionRepository;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PromotionService promotionService;

    @Autowired
    private CheckoutService checkoutService;

    // =========================
    // CREATE BOOKING FLOW
    // Suất chiếu và ghế lấy từ session checkout (do server tạo),
    // giá vé và tiền giảm được tính lại ở server, không tin dữ liệu từ form.
    // =========================
    @Transactional
    public Integer createBookingWithPromotion(CheckoutSessionDTO checkout, Integer promoId,
            String paymentMethod, String userEmail) {

        if (checkout == null || checkout.getShowtimeId() == null) {
            throw new RuntimeException("Phiên thanh toán đã hết hạn, vui lòng chọn lại ghế!");
        }

        Account account = accountRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy thông tin tài khoản người dùng!"));

        Integer showtimeId = checkout.getShowtimeId();
        List<Integer> seatIds = checkout.getSelectedSeatIds();
        bookingService.validateSeats(showtimeId, seatIds);
        seatHoldService.assertFree(showtimeId, seatIds, userEmail);

        // Tính lại giá từ DB
        CheckoutDTO fresh = checkoutService.getCheckoutData(showtimeId, seatIds);
        double total = fresh.getTotalPrice() != null ? fresh.getTotalPrice() : 0.0;
        // Ưu đãi hạng thành viên (tính lại từ hạng hiện tại trong DB), trừ trước khuyến mãi
        if (account.getLoaiTaiKhoan() != null) {
            total -= membershipService.tierDiscount(account.getLoaiTaiKhoan(), total);
        }

        if (promoId != null) {
            LoaiTaiKhoan userType = account.getLoaiTaiKhoan() != null ? account.getLoaiTaiKhoan()
                    : LoaiTaiKhoan.Thuong;
            Promotion promo = promotionService.validatePromotion(promoId, userType);
            if (PromotionService.hasCode(promo) && !promoId.equals(checkout.getAppliedPromoId())) {
                throw new RuntimeException("Khuyến mãi này cần nhập đúng mã trước khi thanh toán");
            }

            int updated = promotionRepository.decreaseQuantityIfAvailable(promoId);
            if (updated == 0) {
                throw new RuntimeException("Khuyến mãi vừa hết lượt");
            }

            double percent = promo.getPhanTramGiam() != null ? promo.getPhanTramGiam().doubleValue() : 0.0;
            total = total - Math.round(total * percent / 100.0);
        }

        Integer maDatVe = bookingService.createBooking(account, showtimeId, seatIds, total, promoId);
        paymentService.createPayment(maDatVe, paymentMethod, total);

        String money = String.format("%,.0f", total).replace(',', '.') + " đ";
        if ("ChuyenKhoan".equals(paymentMethod)) {
            notificationService.notifyBookingOwner(maDatVe, "DatVe", "Đơn #" + maDatVe + " đang chờ chuyển khoản",
                    "Chuyển " + money + " với nội dung AS" + maDatVe + " trong thời gian giữ ghế, quá hạn đơn tự hủy.",
                    "/payment/transfer/" + maDatVe);
        } else {
            notificationService.notifyBookingOwner(maDatVe, "DatVe", "Đã giữ ghế cho đơn #" + maDatVe,
                    "Trả " + money + " tại quầy trước giờ chiếu, quá hạn đơn tự hủy.",
                    "/payment/success?orderId=" + maDatVe);
        }

        // Ghế giờ đã nằm trong đơn, không cần giữ tạm nữa
        seatHoldService.releaseAll(showtimeId, seatIds, userEmail);
        return maDatVe;
    }
}
