package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.user.ReviewRequestDTO;
import com.example.project_web_cinema.dto.user.ReviewResponseDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.movie.Movie;
import com.example.project_web_cinema.entity.rate.Rate;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final AccountRepository accountRepository;
    private final MovieRepository movieRepository;

    public static final String NOT_WATCHED = "Bạn chỉ đánh giá được phim đã xem: phim chiếu rạp cần có vé đã thanh toán và suất đã bắt đầu, phim online cần mở xem trên web.";

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    /**
     * Đã xem phim: có đơn đã thanh toán của phim này mà suất đã bắt đầu (hoặc đã soát vé),
     * hoặc đã mở xem phim online.
     */
    public boolean canReview(String email, Integer movieId) {
        if (email == null || movieId == null) return false;
        Object n = em.createNativeQuery("SELECT "
                        + "(SELECT COUNT(*) FROM DATVE dv JOIN TAIKHOAN tk ON tk.MaTaiKhoan = dv.MaTaiKhoan "
                        + "  JOIN VE v ON v.MaDatVe = dv.MaDatVe JOIN SUATCHIEU sc ON sc.MaSuatChieu = v.MaSuatChieu "
                        + "  WHERE LOWER(tk.Email) = LOWER(?1) AND sc.MaPhim = ?2 AND dv.TrangThai = 'DaThanhToan' "
                        + "  AND (dv.NgayCheckIn IS NOT NULL OR TIMESTAMP(sc.NgayChieu, sc.GioBatDau) <= NOW())) "
                        + "+ (SELECT COUNT(*) FROM LICHSUXEM ls JOIN TAIKHOAN tk2 ON tk2.MaTaiKhoan = ls.MaTaiKhoan "
                        + "  WHERE LOWER(tk2.Email) = LOWER(?1) AND ls.MaPhim = ?2)")
                .setParameter(1, email).setParameter(2, movieId).getSingleResult();
        return ((Number) n).longValue() > 0;
    }

    /** Ghi nhận tài khoản đã mở xem phim online. */
    @Transactional
    public void recordWatch(String email, Integer movieId) {
        em.createNativeQuery("INSERT INTO LICHSUXEM (MaTaiKhoan, MaPhim, NgayXem) "
                        + "SELECT MaTaiKhoan, ?2, NOW() FROM TAIKHOAN WHERE LOWER(Email) = LOWER(?1) "
                        + "ON DUPLICATE KEY UPDATE NgayXem = NOW()")
                .setParameter(1, email).setParameter(2, movieId).executeUpdate();
    }

    @Transactional
    public void saveReview(String email, ReviewRequestDTO request) {
        if (request.getMovieId() == null) {
            throw new RuntimeException("Thiếu thông tin phim!");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new RuntimeException("Số sao phải từ 1 đến 5!");
        }
        if (request.getComment() != null && request.getComment().length() > 255) {
            throw new RuntimeException("Bình luận tối đa 255 ký tự!");
        }

        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản. Vui lòng đăng nhập lại!"));

        Movie movie = movieRepository.findById(request.getMovieId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phim!"));

        if (!canReview(email, request.getMovieId())) {
            throw new RuntimeException(NOT_WATCHED);
        }

        Rate rate = reviewRepository.findByAccount_EmailAndMovie_MaPhim(email, request.getMovieId())
                .orElse(new Rate());

        rate.setAccount(account);
        rate.setMovie(movie);
        rate.setSoSao(request.getRating());
        rate.setBinhLuan(request.getComment());
        rate.setNgayDanhGia(java.time.LocalDateTime.now());

        reviewRepository.save(rate);
    }

    public List<ReviewResponseDTO> getReviewsByMovie(Integer movieId) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        return reviewRepository.findReviewsByMovieId(movieId).stream().map(r -> ReviewResponseDTO.builder()
                .hoTen(r.getAccount().getHoTen())
                .soSao(r.getSoSao())
                .binhLuan(r.getBinhLuan())
                .ngayDanhGia(r.getNgayDanhGia() != null ? r.getNgayDanhGia().format(formatter) : "Gần đây")
                .build()).collect(Collectors.toList());
    }
}