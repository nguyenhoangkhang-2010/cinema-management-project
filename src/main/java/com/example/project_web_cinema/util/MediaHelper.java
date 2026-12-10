package com.example.project_web_cinema.util;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ảnh ngang cho giao diện: phim chỉ lưu poster dọc, nên ảnh ngang lấy từ khung hình
 * trailer YouTube của chính phim đó. Dùng trong template: ${@media.backdrop(m.trailer)}.
 */
@Component("media")
public class MediaHelper {

    private static final Pattern YT = Pattern.compile(
            "(?:youtu\\.be/|youtube\\.com/(?:watch\\?(?:.*&)?v=|embed/|shorts/|v/))([A-Za-z0-9_-]{11})");

    public String ytId(String url) {
        if (url == null || url.isBlank()) return null;
        Matcher m = YT.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    /** Ảnh khung hình độ phân giải cao (có thể không tồn tại; template tự lùi về bản hq). */
    public String backdrop(String trailer) {
        String id = ytId(trailer);
        return id == null ? null : "https://i.ytimg.com/vi/" + id + "/maxresdefault.jpg";
    }

    /** Ảnh khung hình luôn có sẵn (4:3, cắt vừa khung 16:9). */
    public String backdropLow(String trailer) {
        String id = ytId(trailer);
        return id == null ? null : "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
    }
}
