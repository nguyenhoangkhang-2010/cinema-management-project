package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.dto.admin.UserResponseDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.repository.AccountRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private final AccountRepository accountRepository;
    private final com.example.project_web_cinema.service.UserService userService;
    private final org.springframework.security.core.session.SessionRegistry sessionRegistry;

    public AdminUserController(AccountRepository accountRepository,
            com.example.project_web_cinema.service.UserService userService,
            org.springframework.security.core.session.SessionRegistry sessionRegistry) {
        this.accountRepository = accountRepository;
        this.userService = userService;
        this.sessionRegistry = sessionRegistry;
    }

    // 1. Hiển thị danh sách khách hàng
    @GetMapping
    public String listUsers(@RequestParam(required = false) String search, Model model) {
        List<UserResponseDTO> users = accountRepository.findAll().stream()
                .filter(a -> search == null || search.isEmpty() ||
                        (a.getHoTen() != null && a.getHoTen().toLowerCase().contains(search.toLowerCase())) ||
                        (a.getEmail() != null && a.getEmail().toLowerCase().contains(search.toLowerCase())))
                .map(a -> UserResponseDTO.builder()
                        .hoTen(a.getHoTen())
                        .email(a.getEmail())
                        .soDienThoai(a.getSoDienThoai())
                        .vaiTro(a.getVaiTro() != null ? a.getVaiTro().toString() : "N/A")
                        .loaiTaiKhoan(a.getLoaiTaiKhoan() != null ? a.getLoaiTaiKhoan().toString() : "N/A")
                        .trangThai(a.getTrangThai() != null ? a.getTrangThai().toString() : "N/A")
                        .build())
                .collect(Collectors.toList());

        model.addAttribute("users", users);
        model.addAttribute("search", search);
        return "admin/users";
    }

    // 2. Khóa / mở khóa tài khoản; khóa thì đăng xuất ngay mọi phiên của tài khoản đó
    @PostMapping("/toggle-lock")
    public String toggleLockUser(@RequestParam String email, java.security.Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var next = userService.toggleLock(email, principal != null ? principal.getName() : null);
            if (next == com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan.Khoa) {
                for (Object p : sessionRegistry.getAllPrincipals()) {
                    if (p instanceof org.springframework.security.core.userdetails.UserDetails ud
                            && ud.getUsername().equalsIgnoreCase(email)) {
                        sessionRegistry.getAllSessions(p, false).forEach(
                                org.springframework.security.core.session.SessionInformation::expireNow);
                    }
                }
                ra.addFlashAttribute("success", "Đã khóa tài khoản " + email + ". Tài khoản bị đăng xuất ngay.");
            } else {
                ra.addFlashAttribute("success", "Đã mở khóa tài khoản " + email + ".");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}