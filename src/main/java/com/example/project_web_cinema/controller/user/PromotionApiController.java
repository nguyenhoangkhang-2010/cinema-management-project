package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.dto.CheckoutSessionDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.account.LoaiTaiKhoan;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.service.PromotionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/promotion")
public class PromotionApiController {

    @Autowired
    private PromotionService promotionService;

    @Autowired
    private AccountRepository accountRepository;

    // Áp khuyến mãi bằng mã khách nhập: body {"code": "..."}
    @PostMapping("/apply-code")
    public ResponseEntity<?> applyPromotionCode(@RequestBody Map<String, String> payload, HttpSession session) {
        try {
            CheckoutSessionDTO checkoutSession = (CheckoutSessionDTO) session.getAttribute("CHECKOUT_SESSION");
            if (checkoutSession == null) {
                throw new RuntimeException("Vui lòng chọn phim và ghế trước khi áp mã khuyến mãi!");
            }
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            LoaiTaiKhoan userAccountType = accountRepository.findByEmail(auth.getName())
                    .map(Account::getLoaiTaiKhoan).orElse(LoaiTaiKhoan.Thuong);
            if (userAccountType == null) userAccountType = LoaiTaiKhoan.Thuong;

            checkoutSession = promotionService.applyDiscountByCode(checkoutSession,
                    payload != null ? payload.get("code") : null, userAccountType);
            session.setAttribute("CHECKOUT_SESSION", checkoutSession);
            return ResponseEntity.ok(Map.of("success", true, "promoId", checkoutSession.getAppliedPromoId(),
                    "discountAmount", checkoutSession.getDiscountAmount(), "finalTotal", checkoutSession.getFinalTotal()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/apply/{id}")
    public ResponseEntity<?> applyPromotion(
            @PathVariable("id") Integer promoId,
            @RequestBody(required = false) Map<String, Double> payload,
            HttpSession session) {
        try {
            // Chỉ áp mã trên phiên checkout do server tạo (giá gốc tính từ DB, không lấy từ client)
            CheckoutSessionDTO checkoutSession = (CheckoutSessionDTO) session.getAttribute("CHECKOUT_SESSION");
            if (checkoutSession == null) {
                throw new RuntimeException("Vui lòng chọn phim và ghế trước khi áp mã khuyến mãi!");
            }

            // Hạng tài khoản đọc từ DB (authorities chỉ chứa ROLE_Admin/ROLE_User)
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            LoaiTaiKhoan userAccountType = accountRepository.findByEmail(auth.getName())
                    .map(Account::getLoaiTaiKhoan)
                    .orElse(LoaiTaiKhoan.Thuong);
            if (userAccountType == null) {
                userAccountType = LoaiTaiKhoan.Thuong;
            }

            checkoutSession = promotionService.applyDiscount(checkoutSession, promoId, userAccountType);
            session.setAttribute("CHECKOUT_SESSION", checkoutSession);

            return ResponseEntity.ok(Map.of("success", true, "discountAmount", checkoutSession.getDiscountAmount(),
                    "finalTotal", checkoutSession.getFinalTotal()));

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}