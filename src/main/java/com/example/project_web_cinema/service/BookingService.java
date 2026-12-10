package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.repository.BookingRepository;
import com.example.project_web_cinema.repository.ShowtimeRepository;
import com.example.project_web_cinema.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final ShowtimeRepository showtimeRepository;

    /**
     * Kiểm tra danh sách ghế có đặt được cho suất chiếu hay không:
     * suất chiếu chưa bắt đầu, ghế thuộc đúng phòng chiếu, ghế chưa có người đặt.
     */
    @Transactional(readOnly = true)
    public void validateSeats(Integer showtimeId, List<Integer> seatIds) {
        if (showtimeId == null) {
            throw new RuntimeException("Thiếu thông tin suất chiếu!");
        }
        if (seatIds == null || seatIds.isEmpty()) {
            throw new RuntimeException("Vui lòng chọn ít nhất một ghế!");
        }
        if (seatIds.stream().distinct().count() != seatIds.size()) {
            throw new RuntimeException("Danh sách ghế bị trùng lặp!");
        }

        Long upcoming = showtimeRepository.countUpcomingShowtime(showtimeId, LocalDate.now(), LocalTime.now());
        if (upcoming == null || upcoming == 0) {
            throw new RuntimeException("Suất chiếu không tồn tại hoặc đã bắt đầu!");
        }

        Long seatsInRoom = showtimeRepository.countSeatsInShowtimeRoom(showtimeId, seatIds);
        if (seatsInRoom == null || seatsInRoom != seatIds.size()) {
            throw new RuntimeException("Có ghế không thuộc phòng chiếu của suất này!");
        }

        Long activeVenue = showtimeRepository.countActiveVenue(showtimeId);
        if (activeVenue == null || activeVenue == 0) {
            throw new RuntimeException("Rạp hoặc phòng chiếu của suất này đang tạm ngưng hoạt động!");
        }

        String movieStatus = bookingRepository.movieStatusOfShowtime(showtimeId);
        if (!"DangChieu".equals(movieStatus) && !"SapChieu".equals(movieStatus)) {
            throw new RuntimeException("Phim của suất này không còn bán vé tại rạp!");
        }

        Long secs = bookingRepository.secondsUntilShowtime(showtimeId);
        if (secs == null || secs <= 0) {
            throw new RuntimeException("Suất chiếu này đã bắt đầu, vui lòng chọn suất khác!");
        }

        Long broken = showtimeRepository.countBrokenSeats(seatIds);
        if (broken != null && broken > 0) {
            throw new RuntimeException("Có ghế đang bảo trì, vui lòng chọn ghế khác!");
        }

        Long booked = ticketRepository.countBookedSeats(showtimeId, seatIds);
        if (booked != null && booked > 0) {
            throw new RuntimeException("Có ghế vừa được người khác đặt, vui lòng chọn ghế khác!");
        }
    }

    /**
     * Tạo đơn đặt vé. Tổng tiền phải được tính ở server (không lấy từ form).
     */
    @Transactional
    public Integer createBooking(Account account, Integer showtimeId, List<Integer> seatIds,
            Double totalAmount, Integer promoId) {
        validateSeats(showtimeId, seatIds);

        // Đơn mới luôn chờ thanh toán: chỉ chuyển sang DaThanhToan khi nhân viên xác nhận đã nhận tiền
        bookingRepository.insertBooking(
                account.getMaTaiKhoan(),
                "ChoThanhToan",
                totalAmount,
                promoId);

        Integer maDatVe = bookingRepository.getLastInsertId();

        try {
            for (Integer seatId : seatIds) {
                ticketRepository.insertTicket(maDatVe, showtimeId, seatId);
            }
        } catch (DataIntegrityViolationException e) {
            // Ràng buộc UNIQUE (MaSuatChieu, MaGhe) chặn trường hợp 2 người đặt cùng lúc
            throw new RuntimeException("Có ghế vừa được người khác đặt, vui lòng chọn ghế khác!");
        }

        return maDatVe;
    }
}
