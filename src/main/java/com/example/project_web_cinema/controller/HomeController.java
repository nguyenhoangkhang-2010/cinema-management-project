package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.entity.movie.Movie;
import com.example.project_web_cinema.entity.movie.TrangThaiPhim;
import com.example.project_web_cinema.entity.promotion.TrangThaiKhuyenMai;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.PromotionRepository;
import com.example.project_web_cinema.service.HomeService;
import com.example.project_web_cinema.service.UserStoreService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.List;

@Controller
public class HomeController {
    private final HomeService homeService;
    private final MovieRepository movieRepository;
    private final UserStoreService userStoreService;
    private final PromotionRepository promotionRepository;

    public HomeController(HomeService homeService, MovieRepository movieRepository, UserStoreService userStoreService,
            PromotionRepository promotionRepository) {
        this.homeService = homeService;
        this.movieRepository = movieRepository;
        this.userStoreService = userStoreService;
        this.promotionRepository = promotionRepository;
    }

    @GetMapping({ "/", "/home" })
    public String home(Model model) {
        model.addAttribute("homeData", userStoreService.getHomepageData());

        var dataHome = homeService.getHome();
        if (dataHome != null) {
            model.addAttribute("khuyenMai",
                    dataHome.getKhuyenMai() != null ? dataHome.getKhuyenMai() : new ArrayList<>());
        }

        List<Movie> dsPhimTrangChu = movieRepository.findByTrangThai(TrangThaiPhim.DangChieu);
        model.addAttribute("phimDangChieu", dsPhimTrangChu != null ? dsPhimTrangChu : new ArrayList<>());
        model.addAttribute("phimSapChieu", movieRepository.findByTrangThai(TrangThaiPhim.SapChieu));

        // Top bán chạy theo số vé thật; chỉ hiện khi có từ 3 phim trở lên để thứ hạng có ý nghĩa
        List<Integer> topIds = movieRepository.findTopSellingShowingMovieIds();
        java.util.Map<Integer, Movie> byId = new java.util.HashMap<>();
        movieRepository.findAllById(topIds).forEach(m -> byId.put(m.getMaPhim(), m));
        List<Movie> topPhim = topIds.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
        model.addAttribute("topPhim", topPhim.size() >= 3 ? topPhim : new ArrayList<Movie>());
        model.addAttribute("phimOnline", movieRepository.findByTrangThai(TrangThaiPhim.Online));

        // Ưu đãi đang dùng được hôm nay: đang hoạt động, trong thời hạn, còn lượt, không phải mã riêng
        java.time.LocalDate today = java.time.LocalDate.now();
        model.addAttribute("uuDai", promotionRepository.findAll().stream()
                .filter(p -> p.getTrangThaiKhuyenMai() == TrangThaiKhuyenMai.HoatDong)
                .filter(p -> p.getMaCode() == null || p.getMaCode().isBlank())
                .filter(p -> p.getNgayBatDau() == null || !p.getNgayBatDau().isAfter(today))
                .filter(p -> p.getNgayKetThuc() == null || !p.getNgayKetThuc().isBefore(today))
                .filter(p -> p.getSoLuong() == null || p.getSoLuong() > 0)
                .limit(4).toList());

        return "user/home";
    }
}
