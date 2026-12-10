package com.example.project_web_cinema.controller.api;

import com.example.project_web_cinema.service.WatchProgressService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Lưu vị trí đang xem phim online (gọi định kỳ từ trình phát). */
@RestController
@RequiredArgsConstructor
public class WatchProgressApiController {

    private final WatchProgressService watchProgressService;

    @PostMapping("/api/watch/{movieId}/progress")
    public ResponseEntity<Void> save(@PathVariable Integer movieId, @RequestBody Map<String, Number> body, Authentication auth) {
        Number pos = body.get("position"), dur = body.get("duration");
        if (pos != null && dur != null) {
            watchProgressService.save(auth.getName(), movieId, pos.intValue(), dur.intValue());
        }
        return ResponseEntity.noContent().build();
    }
}
