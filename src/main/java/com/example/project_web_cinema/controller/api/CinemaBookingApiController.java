package com.example.project_web_cinema.controller.api;

import com.example.project_web_cinema.dto.user.BookingDTOs;
import com.example.project_web_cinema.service.CinemaBookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Sơ đồ ghế theo suất chiếu (chỉ đọc), dùng ở trang quản lý suất chiếu
@RestController
@RequestMapping("/api/booking")
@RequiredArgsConstructor
public class CinemaBookingApiController {

    private final CinemaBookingService cinemaBookingService;

    @GetMapping("/seats/{roomId}/{showtimeId}")
    public ResponseEntity<List<BookingDTOs.SeatResDTO>> getSeats(@PathVariable Integer roomId,
            @PathVariable Integer showtimeId) {
        return ResponseEntity.ok(cinemaBookingService.getSeats(roomId, showtimeId));
    }
}
