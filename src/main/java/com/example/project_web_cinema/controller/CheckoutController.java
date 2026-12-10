package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.dto.user.CheckoutDTO;
import com.example.project_web_cinema.dto.CheckoutSessionDTO;
import com.example.project_web_cinema.service.BookingService;
import com.example.project_web_cinema.service.CheckoutService;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final BookingService bookingService;
    private final com.example.project_web_cinema.service.SeatHoldService seatHoldService;
    private final com.example.project_web_cinema.service.MembershipService membershipService;
    private final com.example.project_web_cinema.repository.AccountRepository accountRepository;

    @GetMapping("/checkout/{showtimeId}")
    public String prepareCheckoutSession(@PathVariable Integer showtimeId,
            @RequestParam("seats") List<Integer> seatIds,
            HttpSession session,
            RedirectAttributes redirectAttributes,
            org.springframework.security.core.Authentication auth) {

        CheckoutDTO checkoutData;
        try {
            // Suất còn hiệu lực, ghế đúng phòng và chưa có người đặt
            bookingService.validateSeats(showtimeId, seatIds);
            // Giữ các ghế này cho khách trong suốt phiên thanh toán; lỗi nếu khách khác đang giữ
            seatHoldService.holdForCheckout(showtimeId, seatIds, auth.getName());
            checkoutData = checkoutService.getCheckoutData(showtimeId, seatIds);
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/book/showtime/" + showtimeId;
        }

        CheckoutSessionDTO sessionDTO = new CheckoutSessionDTO();
        sessionDTO.setShowtimeId(checkoutData.getShowtimeId());
        // Ưu đãi hạng thành viên trừ trước; khuyến mãi áp trên phần còn lại
        double seatsTotal = checkoutData.getTotalPrice() != null ? checkoutData.getTotalPrice() : 0.0;
        var tier = accountRepository.findByEmail(auth.getName()).map(a -> a.getLoaiTaiKhoan()).orElse(null);
        double tierOff = tier == null ? 0 : membershipService.tierDiscount(tier, seatsTotal);
        double afterTier = seatsTotal - tierOff;
        sessionDTO.setSeatsTotal(seatsTotal);
        sessionDTO.setTierDiscount(tierOff);
        sessionDTO.setTierName(tierOff > 0 ? com.example.project_web_cinema.service.MembershipService.label(tier)
                + " (-" + membershipService.discountPercent(tier) + "%)" : null);
        sessionDTO.setOriginalTotal(afterTier);
        sessionDTO.setTotalPrice(afterTier);
        sessionDTO.setFinalTotal(afterTier);
        sessionDTO.setDiscountAmount(0.0);
        sessionDTO.setPoster(checkoutData.getPoster());
        sessionDTO.setMovieName(checkoutData.getMovieName());
        sessionDTO.setDoTuoi(checkoutData.getDoTuoi());
        sessionDTO.setCinemaName(checkoutData.getCinemaName());
        sessionDTO.setRoomName(checkoutData.getRoomName());
        sessionDTO.setShowTime(checkoutData.getShowTime());
        sessionDTO.setShowDate(checkoutData.getShowDate());

        List<CheckoutSessionDTO.SeatDetailDTO> seatDetails = checkoutData.getSelectedSeats().stream().map(s -> {
            CheckoutSessionDTO.SeatDetailDTO sd = new CheckoutSessionDTO.SeatDetailDTO();
            sd.setSeatId(s.getSeatId());
            sd.setSeatNumber(s.getSeatNumber());
            sd.setSeatType(s.getSeatType());
            sd.setSeatTotalPrice(s.getSeatTotalPrice());
            return sd;
        }).collect(Collectors.toList());

        sessionDTO.setSelectedSeats(seatDetails);
        sessionDTO.setSelectedSeatIds(seatIds);

        session.setAttribute("CHECKOUT_SESSION", sessionDTO);

        return "redirect:/checkout";
    }
}