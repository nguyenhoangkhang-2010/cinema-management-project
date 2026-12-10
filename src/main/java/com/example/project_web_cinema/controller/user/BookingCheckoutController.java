package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.dto.CheckoutSessionDTO;
import com.example.project_web_cinema.dto.PaymentRequestDTO;
import com.example.project_web_cinema.service.BookingPromotionService;
import com.example.project_web_cinema.service.PromotionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;

@Controller
public class BookingCheckoutController {

    @Autowired
    private BookingPromotionService bookingPromotionService;

    @Autowired
    private PromotionService promotionService;

    @Autowired
    private com.example.project_web_cinema.service.BankTransferService bankTransferService;

    @Autowired
    private com.example.project_web_cinema.repository.BookingRepository bookingRepository;

    @GetMapping("/checkout")
    public String showCheckoutPage(
            @RequestParam(required = false) Integer promoId,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        Object checkoutSession = session.getAttribute("CHECKOUT_SESSION");
        if (checkoutSession == null) {
            if (promoId != null) {
                // Lưu mã KM vào Session và điều hướng sang trang Đặt Phim
                session.setAttribute("SAVED_PROMO_ID", promoId);
                redirectAttributes.addFlashAttribute("success",
                        "Đã lưu mã! Vui lòng chọn phim và ghế để hệ thống áp dụng giảm giá.");
                return "redirect:/movies/showing";
            }
            redirectAttributes.addFlashAttribute("error", "Vui lòng chọn phim và ghế trước khi thanh toán!");
            return "redirect:/";
        }

        // Nếu có mã ưu đãi đã lưu từ trước, tự động nhúng vào URL
        if (promoId == null && session.getAttribute("SAVED_PROMO_ID") != null) {
            return "redirect:/checkout?promoId=" + session.getAttribute("SAVED_PROMO_ID");
        }

        model.addAttribute("checkout", checkoutSession);
        model.addAttribute("activePromotions", promotionService.getPromotionsHoatDong());
        model.addAttribute("transferEnabled", bankTransferService.isEnabled());
        model.addAttribute("holdMinutes", bankTransferService.getHoldMinutes());
        model.addAttribute("cutoffMinutes", bankTransferService.getCounterCutoffMinutes());
        return "user/checkout";
    }

    @PostMapping("/payment/confirm")
    public String confirmPayment(
            @ModelAttribute PaymentRequestDTO paymentRequest,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String userEmail = auth.getName(); // Lấy email từ phiên đăng nhập

            // Suất chiếu, ghế và giá lấy từ session do server tạo, KHÔNG lấy từ form
            CheckoutSessionDTO checkout = (CheckoutSessionDTO) session.getAttribute("CHECKOUT_SESSION");
            if (checkout == null) {
                redirectAttributes.addFlashAttribute("error", "Phiên thanh toán đã hết hạn, vui lòng chọn lại ghế!");
                return "redirect:/";
            }
            if (paymentRequest.getShowtimeId() != null
                    && !paymentRequest.getShowtimeId().equals(checkout.getShowtimeId())) {
                throw new RuntimeException("Thông tin suất chiếu đã thay đổi, vui lòng tải lại trang thanh toán!");
            }

            String method = paymentRequest.getPaymentMethod() == null ? "TienMat" : paymentRequest.getPaymentMethod().trim();
            if ("ChuyenKhoan".equals(method) && !bankTransferService.isEnabled()) {
                throw new RuntimeException("Rạp chưa mở nhận chuyển khoản, vui lòng chọn trả tại quầy.");
            }
            if ("TienMat".equals(method)) {
                // Đơn trả tại quầy được giữ đến trước giờ chiếu; quá sát giờ thì phải chuyển khoản
                Long secs = bookingRepository.secondsUntilShowtime(checkout.getShowtimeId());
                if (secs == null || secs < bankTransferService.getCounterCutoffMinutes() * 60L) {
                    throw new RuntimeException("Suất chiếu sắp bắt đầu, không giữ ghế để trả tại quầy được. Vui lòng chuyển khoản.");
                }
            }

            // Hạng tài khoản được đọc từ DB bên trong service
            Integer orderId = bookingPromotionService.createBookingWithPromotion(
                    checkout, paymentRequest.getPromoId(), method, userEmail);

            session.removeAttribute("CHECKOUT_SESSION");
            session.removeAttribute("SAVED_PROMO_ID"); // Xóa mã tạm sau khi đặt vé

            // Chuyển khoản: sang trang mã VietQR; trả tại quầy: sang vé (chờ thanh toán)
            return "ChuyenKhoan".equals(method)
                    ? "redirect:/payment/transfer/" + orderId
                    : "redirect:/payment/success?orderId=" + orderId;

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/checkout";
        }
    }
}