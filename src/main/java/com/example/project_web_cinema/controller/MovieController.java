package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.entity.movie.Movie;
import com.example.project_web_cinema.entity.movie.TrangThaiPhim;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.VideoRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;

@Controller
public class MovieController {

    private final MovieRepository movieRepository;
    private final VideoRepository videoRepository;
    private final com.example.project_web_cinema.service.ReviewService reviewService;
    private final com.example.project_web_cinema.service.WatchProgressService watchProgressService;

    public MovieController(MovieRepository movieRepository, VideoRepository videoRepository,
            com.example.project_web_cinema.service.ReviewService reviewService,
            com.example.project_web_cinema.service.WatchProgressService watchProgressService) {
        this.watchProgressService = watchProgressService;
        this.movieRepository = movieRepository;
        this.videoRepository = videoRepository;
        this.reviewService = reviewService;
    }

    // Trang danh sách Phim Online
    @GetMapping("/phim-online")
    public String onlineMovies(Model model, org.springframework.security.core.Authentication auth) {
        model.addAttribute("movies", movieRepository.findByTrangThai(TrangThaiPhim.Online));
        if (auth != null && auth.isAuthenticated()) {
            model.addAttribute("continueWatching", watchProgressService.inProgress(auth.getName(), 8));
        }
        return "user/online_movies";
    }

    // Trang Xem Phim Online
    @GetMapping("/watch/{id}")
    public String watchMovie(@PathVariable Integer id, Model model,
            org.springframework.security.core.Authentication auth) {
        Movie movie = movieRepository.findById(id).orElse(null);
        // Kiểm tra phim có tồn tại và đúng trạng thái Online không
        if (movie == null || movie.getTrangThai() != TrangThaiPhim.Online) {
            return "redirect:/phim-online?error=NotFound";
        }
        model.addAttribute("movie", movie);
        // Ghi nhận đã xem để mở quyền đánh giá phim
        if (auth != null && auth.isAuthenticated()) {
            try { reviewService.recordWatch(auth.getName(), id); } catch (Exception ignored) { }
            model.addAttribute("resumeAt", watchProgressService.resumeAt(auth.getName(), id));
        }

        // Lấy danh sách link Video theo ID Phim (Lấy từ DB thông qua VideoRepository)
        List<Object[]> videos = videoRepository.findVideosByMovieId(id);
        model.addAttribute("videos", videos);

        // Phim online khác để gợi ý xem tiếp
        model.addAttribute("relatedMovies", movieRepository.findByTrangThai(TrangThaiPhim.Online).stream()
                .filter(m -> !m.getMaPhim().equals(id)).limit(6).toList());

        return "user/watch_movie";
    }
}
