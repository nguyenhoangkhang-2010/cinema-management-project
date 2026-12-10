package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.dto.admin.ShowtimeRequestDTO;
import com.example.project_web_cinema.service.admin.AdminShowtimeService;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.RoomRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;
import java.time.LocalDate;

@Controller
@RequestMapping("/admin/showtimes")
public class AdminShowtimeController {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.project_web_cinema.service.AuditService audit;

    private final AdminShowtimeService showtimeService;
    private final MovieRepository movieRepository;
    private final RoomRepository roomRepository;

    public AdminShowtimeController(AdminShowtimeService showtimeService, MovieRepository movieRepository,
            RoomRepository roomRepository) {
        this.showtimeService = showtimeService;
        this.movieRepository = movieRepository;
        this.roomRepository = roomRepository;
    }

    @GetMapping
    public String listShowtimes(@RequestParam(required = false) String search,
            @RequestParam(required = false) LocalDate ngayChieu,
            @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("showtimes", showtimeService.searchShowtimes(search, ngayChieu,
                PageRequest.of(page - 1, 10, Sort.by(Sort.Direction.DESC, "ngayChieu", "gioBatDau"))));
        model.addAttribute("search", search);
        model.addAttribute("ngayChieu", ngayChieu);

        if (!model.containsAttribute("showtime")) {
            model.addAttribute("showtime", new ShowtimeRequestDTO());
        }
        model.addAttribute("movies", movieRepository.findAll());
        model.addAttribute("rooms", roomRepository.findAll());

        return "admin/showtimes";
    }

    @PostMapping("/save")
    public String saveShowtime(@RequestParam(required = false) Integer maSuatChieu,
            @Valid @ModelAttribute("showtime") ShowtimeRequestDTO dto,
            BindingResult result, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng nhập đầy đủ thông tin hợp lệ!");
            return "redirect:/admin/showtimes";
        }
        try {
            if (maSuatChieu != null) {
                showtimeService.updateShowtime(maSuatChieu, dto);
                redirectAttributes.addFlashAttribute("success", "Cập nhật suất chiếu thành công!");
            } else {
                showtimeService.addShowtime(dto);
                redirectAttributes.addFlashAttribute("success", "Thêm suất chiếu thành công!");
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/showtimes";
    }

    @PostMapping("/bulk")
    public String bulk(@RequestParam Integer maPhim, @RequestParam Integer maPhong,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate tuNgay,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate denNgay,
            @RequestParam String cacGio, @RequestParam java.math.BigDecimal giaVe,
            @RequestParam(defaultValue = "15") int donPhong, RedirectAttributes redirectAttributes) {
        try {
            java.util.List<java.time.LocalTime> starts = new java.util.ArrayList<>();
            for (String part : cacGio.split("[,;\\s]+")) {
                if (part.isBlank()) continue;
                try {
                    starts.add(java.time.LocalTime.parse(part.trim().length() == 4 ? "0" + part.trim() : part.trim()));
                } catch (java.time.format.DateTimeParseException e) {
                    throw new RuntimeException("Giờ \"" + part.trim() + "\" không đúng dạng HH:mm");
                }
            }
            long days = java.time.temporal.ChronoUnit.DAYS.between(tuNgay, denNgay) + 1;
            java.util.List<String> skipped = showtimeService.addBulk(maPhim, maPhong, tuNgay, denNgay, starts, giaVe, donPhong);
            long created = days * starts.stream().distinct().count() - skipped.size();
            redirectAttributes.addFlashAttribute("success", "Đã tạo " + created + " suất chiếu.");
            audit.log("THEM_SUAT_HANG_LOAT", "Phim #" + maPhim + ", phòng #" + maPhong,
                    tuNgay + " đến " + denNgay + " lúc " + cacGio + ": tạo " + created + ", bỏ qua " + skipped.size());
            if (!skipped.isEmpty()) {
                redirectAttributes.addFlashAttribute("error", "Bỏ qua " + skipped.size() + " suất: "
                        + String.join("; ", skipped.subList(0, Math.min(5, skipped.size())))
                        + (skipped.size() > 5 ? "; …" : ""));
            }
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/showtimes";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        try {
            showtimeService.deleteShowtime(id);
            redirectAttributes.addFlashAttribute("success", "Xóa suất chiếu thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/showtimes";
    }

    @GetMapping("/api/{id}")
    @ResponseBody
    public ShowtimeRequestDTO getShowtimeApi(@PathVariable Integer id) {
        return showtimeService.getShowtimeRequestDTO(id);
    }
}