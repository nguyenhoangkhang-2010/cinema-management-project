package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.repository.AuditLogRepository;
import com.example.project_web_cinema.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Nhật ký thao tác quản trị (chỉ xem). */
@Controller
@RequestMapping("/admin/audit")
@RequiredArgsConstructor
public class AdminAuditController {

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    public String list(@RequestParam(required = false) String action, @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "1") int page, Model model) {
        String a = action == null || action.isBlank() ? null : action;
        String s = q == null || q.isBlank() ? null : q.trim();
        model.addAttribute("logs", auditLogRepository.search(a, s, PageRequest.of(Math.max(page, 1) - 1, 30)));
        model.addAttribute("actions", auditLogRepository.actions());
        model.addAttribute("labels", AuditService.LABELS);
        model.addAttribute("action", a);
        model.addAttribute("q", s);
        return "admin/audit";
    }
}
