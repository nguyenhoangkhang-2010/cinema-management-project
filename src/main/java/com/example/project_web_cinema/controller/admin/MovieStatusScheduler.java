package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.repository.MovieRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MovieStatusScheduler {

    private static final Logger logger = LoggerFactory.getLogger(MovieStatusScheduler.class);
    private final MovieRepository movieRepository;

    public MovieStatusScheduler(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    /** Chạy lúc 0 giờ mỗi ngày và một lần khi server khởi động (máy có thể tắt lúc nửa đêm). */
    @Scheduled(cron = "0 0 0 * * ?")
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void checkAndUpdateMovieStatus() {
        int expired = movieRepository.updateExpiredMoviesToOnline();
        int released = movieRepository.updateReleasedMoviesToNowShowing();
        logger.info("Cập nhật trạng thái phim: {} phim hết hạn chiếu chuyển sang Online, {} phim tới ngày khởi chiếu chuyển sang Đang chiếu.",
                expired, released);
    }
}
