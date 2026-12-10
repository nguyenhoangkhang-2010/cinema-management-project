package com.example.project_web_cinema.controller.api;

import com.example.project_web_cinema.service.SeatHoldService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Giữ ghế tạm khi khách đang chọn ghế (mỗi lần bấm một ghế). */
@RestController
@RequestMapping("/api/seat-holds")
@RequiredArgsConstructor
public class SeatHoldApiController {

    private final SeatHoldService seatHoldService;

    /** Ghế đang được người khác giữ và ghế mình đang giữ. */
    @GetMapping("/{showtimeId}")
    public Map<String, Object> state(@PathVariable Integer showtimeId, Authentication auth) {
        return Map.of("held", seatHoldService.heldByOthers(showtimeId, auth.getName()),
                "mine", seatHoldService.heldBy(showtimeId, auth.getName()));
    }

    @PostMapping("/{showtimeId}/{seatId}")
    public ResponseEntity<Map<String, Object>> hold(@PathVariable Integer showtimeId, @PathVariable Integer seatId,
            Authentication auth) {
        return switch (seatHoldService.hold(showtimeId, seatId, auth.getName())) {
            case OK -> ResponseEntity.ok(Map.of("ok", true));
            case TAKEN -> ResponseEntity.status(409).body(Map.of("ok", false,
                    "message", "Ghế này vừa được khách khác chọn. Vui lòng chọn ghế khác."));
            case LIMIT -> ResponseEntity.status(409).body(Map.of("ok", false,
                    "message", "Mỗi lần đặt tối đa " + SeatHoldService.MAX_PER_OWNER + " ghế."));
        };
    }

    @DeleteMapping("/{showtimeId}/{seatId}")
    public Map<String, Object> release(@PathVariable Integer showtimeId, @PathVariable Integer seatId,
            Authentication auth) {
        seatHoldService.release(showtimeId, seatId, auth.getName());
        return Map.of("ok", true);
    }
}
