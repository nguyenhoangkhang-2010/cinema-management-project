package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.service.SeatSelectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@RequiredArgsConstructor
public class BookTicketController {

    private final SeatSelectionService seatSelectionService;
    private final com.example.project_web_cinema.repository.BookingRepository bookingRepository;

    @GetMapping("/book/showtime/{id}")
    public String showSeatSelection(@PathVariable Integer id, Model model) {
        // Không mở sơ đồ ghế cho suất đã bắt đầu hoặc thuộc phim không bán vé (Online, ngừng chiếu)
        String movieStatus = bookingRepository.movieStatusOfShowtime(id);
        Long secs = bookingRepository.secondsUntilShowtime(id);
        if (movieStatus == null || secs == null) return "redirect:/?error=ShowtimeNotFound";
        if ((!"DangChieu".equals(movieStatus) && !"SapChieu".equals(movieStatus)) || secs <= 0) {
            return "redirect:/?error=ShowtimeClosed";
        }
        try {
            model.addAttribute("data", seatSelectionService.getSeatSelectionData(id));
            return "user/seat-selection";
        } catch (Exception e) {
            return "redirect:/?error=ShowtimeNotFound";
        }
    }

    @GetMapping({ "/book/{id}", "/book/movie/{id}", "/ticket/{id}", "/dat-ve/{id}" })
    public String redirectToMovieDetail(@PathVariable Integer id) {
        return "redirect:/movies/detail/" + id;
    }
}