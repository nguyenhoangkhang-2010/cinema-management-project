package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Quên mật khẩu và đặt mật khẩu mới qua đường dẫn trong email. */
@Controller
@RequiredArgsConstructor
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    @GetMapping("/forgot-password")
    public String forgotForm(Model model) {
        model.addAttribute("available", passwordResetService.isAvailable());
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgotSubmit(@RequestParam String email, Model model) {
        passwordResetService.request(email);
        model.addAttribute("available", passwordResetService.isAvailable());
        // Cùng một câu trả lời dù email có tồn tại hay không
        model.addAttribute("sent", true);
        return "forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetForm(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token);
        model.addAttribute("valid", passwordResetService.isValid(token));
        model.addAttribute("minLength", PasswordResetService.MIN_LENGTH);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetSubmit(@RequestParam String token, @RequestParam String password,
            @RequestParam String confirm, Model model) {
        model.addAttribute("token", token);
        model.addAttribute("minLength", PasswordResetService.MIN_LENGTH);
        if (!password.equals(confirm)) {
            model.addAttribute("valid", passwordResetService.isValid(token));
            model.addAttribute("error", "Hai mật khẩu chưa khớp.");
            return "reset-password";
        }
        try {
            passwordResetService.reset(token, password);
            return "redirect:/login?reset";
        } catch (RuntimeException e) {
            model.addAttribute("valid", passwordResetService.isValid(token));
            model.addAttribute("error", e.getMessage());
            return "reset-password";
        }
    }
}
