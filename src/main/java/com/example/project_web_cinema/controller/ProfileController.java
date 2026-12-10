package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.dto.UserDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.ArrayList;

@Controller
public class ProfileController {
    private final UserService userService;
    private final AccountRepository accountRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final com.example.project_web_cinema.service.MembershipService membershipService;

    public ProfileController(UserService userService, AccountRepository accountRepository,
            org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
            com.example.project_web_cinema.service.MembershipService membershipService) {
        this.userService = userService;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.membershipService = membershipService;
    }

    @PostMapping("/profile/password")
    public String changePassword(Authentication authentication,
            @RequestParam("matKhauHienTai") String current,
            @RequestParam("matKhauMoi") String next,
            @RequestParam("nhapLaiMatKhauMoi") String confirm,
            org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            userService.changePassword(authentication.getName(), current, next, confirm, passwordEncoder);
            ra.addFlashAttribute("pwSuccess", "Đã đổi mật khẩu.");
        } catch (Exception e) {
            ra.addFlashAttribute("pwError", e.getMessage());
        }
        return "redirect:/profile#secTitle";
    }

    @GetMapping("/profile")
    public String showProfilePage(Authentication authentication, Model model) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        String currentEmail = authentication.getName();

        try {
            UserDTO userProfile = userService.getProfileByEmail(currentEmail);
            if (userProfile.getDanhSachVe() == null) {
                userProfile.setDanhSachVe(new ArrayList<>());
            }
            model.addAttribute("user", userProfile);
            // Tổng chi tiêu và mốc hạng tiếp theo cho thẻ thành viên
            long spend = membershipService.totalSpendByEmail(currentEmail);
            model.addAttribute("spend", spend);
            try {
                model.addAttribute("tierPct", membershipService.discountPercent(
                        com.example.project_web_cinema.entity.account.LoaiTaiKhoan.valueOf(userProfile.getLoaiTaiKhoan())));
            } catch (Exception ignored) { }
            if (spend < membershipService.getVipThreshold()) {
                model.addAttribute("nextTier", "VIP");
                model.addAttribute("nextNeed", membershipService.getVipThreshold() - spend);
                model.addAttribute("nextPct", spend * 100 / membershipService.getVipThreshold());
            } else if (spend < membershipService.getVipProThreshold()) {
                model.addAttribute("nextTier", "VIP Pro");
                model.addAttribute("nextNeed", membershipService.getVipProThreshold() - spend);
                model.addAttribute("nextPct", spend * 100 / membershipService.getVipProThreshold());
            }
        } catch (Exception e) {
            UserDTO fallbackUser = UserDTO.builder()
                    .hoTen("Thành Viên All Star")
                    .email(currentEmail)
                    .vaiTro("User")
                    .loaiTaiKhoan("Thuong")
                    .trangThai("HoatDong")
                    .danhSachVe(new ArrayList<>())
                    .build();
            model.addAttribute("user", fallbackUser);
        }
        return "user/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(Authentication authentication,
                                @RequestParam(value = "hoTen", required = false) String hoTen,
                                @RequestParam(value = "soDienThoai", required = false) String soDienThoai,
                                @RequestParam(value = "ngaySinh", required = false)
                                @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate ngaySinh) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        String currentEmail = authentication.getName();

        try {
            Account account = accountRepository.findByEmail(currentEmail)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + currentEmail));

            if (hoTen != null && !hoTen.trim().isEmpty()) {
                account.setHoTen(hoTen);
            }

            if (soDienThoai != null) {
                account.setSoDienThoai(soDienThoai);
            }

            if (ngaySinh != null) {
                account.setNgaySinh(ngaySinh);
            }

            accountRepository.save(account);

        } catch (Exception e) {

            e.printStackTrace();
            return "redirect:/profile?error";
        }

        return "redirect:/profile?success";
    }
}