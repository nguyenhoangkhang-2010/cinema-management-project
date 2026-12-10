package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.service.admin.ReportService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.time.LocalDate;

/** Báo cáo doanh thu theo khoảng ngày, xem trên web hoặc tải file Excel. */
@Controller
@RequestMapping("/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportService reportService;

    @GetMapping
    public String report(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Model model) {
        LocalDate[] r = range(from, to);
        model.addAttribute("from", r[0]);
        model.addAttribute("to", r[1]);
        model.addAttribute("summary", reportService.summary(r[0], r[1]));
        model.addAttribute("byMovie", reportService.byMovie(r[0], r[1]));
        model.addAttribute("byCinema", reportService.byCinema(r[0], r[1]));
        model.addAttribute("byDay", reportService.byDay(r[0], r[1]));
        model.addAttribute("occupancy", reportService.occupancy(r[0], r[1]));
        return "admin/reports";
    }

    @GetMapping("/export")
    public void export(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        LocalDate[] r = range(from, to);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"bao-cao-doanh-thu_" + r[0] + "_" + r[1] + ".xlsx\"");
        reportService.exportXlsx(r[0], r[1], response.getOutputStream());
    }

    /** Mặc định từ đầu tháng tới hôm nay; đảo lại nếu nhập ngược; tối đa 366 ngày. */
    private static LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate t = to != null ? to : LocalDate.now();
        LocalDate f = from != null ? from : t.withDayOfMonth(1);
        if (f.isAfter(t)) { LocalDate x = f; f = t; t = x; }
        if (f.isBefore(t.minusDays(366))) f = t.minusDays(366);
        return new LocalDate[] { f, t };
    }
}
