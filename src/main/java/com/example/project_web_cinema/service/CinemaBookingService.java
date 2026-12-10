package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.user.BookingDTOs;
import java.util.List;

public interface CinemaBookingService {
    List<BookingDTOs.SeatResDTO> getSeats(Integer roomId, Integer showtimeId);
}
