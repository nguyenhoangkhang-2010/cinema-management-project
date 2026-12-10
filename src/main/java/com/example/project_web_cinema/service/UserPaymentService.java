package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.user.TicketHistoryDTO;
import java.util.List;

public interface UserPaymentService {
    Integer processBooking(String email, Integer showtimeId, List<Integer> seatIds);

    List<TicketHistoryDTO> getHistory(String email);

    boolean isOrderValid(Integer orderId);

    /** Chi tiết một đơn, chỉ khi đơn thuộc tài khoản có email này. */
    java.util.Optional<TicketHistoryDTO> getOwnBooking(Integer orderId, String email);
}