package com.example.project_web_cinema.repository;

import com.example.project_web_cinema.entity.moviescreening.MovieScreening;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface MovieScreeningRepository extends JpaRepository<MovieScreening, Integer> {

        // Lọc theo Tên phim và Ngày chiếu
        @Query("SELECT s FROM MovieScreening s LEFT JOIN s.movie m LEFT JOIN s.room r " +
                        "WHERE (:search IS NULL OR m.tenPhim LIKE %:search%) " +
                        "AND (:ngayChieu IS NULL OR s.ngayChieu = :ngayChieu)")
        Page<MovieScreening> findShowtimesWithFilters(@Param("search") String search,
                        @Param("ngayChieu") LocalDate ngayChieu, Pageable pageable);

        // Các suất của một phòng trong khoảng ngày (để kiểm tra trùng giờ kể cả suất qua nửa đêm)
        @Query("SELECT s FROM MovieScreening s WHERE s.room.maPhong = :roomId AND s.ngayChieu BETWEEN :from AND :to "
                        + "AND (:excludeId IS NULL OR s.maSuatChieu != :excludeId)")
        List<MovieScreening> findInRoomBetween(@Param("roomId") Integer roomId, @Param("from") LocalDate from,
                        @Param("to") LocalDate to, @Param("excludeId") Integer excludeId);


        // Suất chưa bắt đầu: ngày sau hôm nay, hoặc hôm nay nhưng chưa tới giờ chiếu
        String UPCOMING = "(s.ngayChieu > CURRENT_DATE OR (s.ngayChieu = CURRENT_DATE AND s.gioBatDau > CURRENT_TIME))";

        // DÀNH CHO API AJAX TRANG CHI TIẾT PHIM (TỐI ƯU HIỆU NĂNG)
        @Query("SELECT DISTINCT c.maRap, c.tenRap " +
                        "FROM MovieScreening s JOIN s.room r JOIN r.cinema c " +
                        "WHERE s.movie.maPhim = :movieId AND " + UPCOMING)
        List<Object[]> findDistinctCinemasByMovieId(@Param("movieId") Integer movieId);

        @Query("SELECT DISTINCT s.ngayChieu " +
                        "FROM MovieScreening s JOIN s.room r " +
                        "WHERE s.movie.maPhim = :movieId AND r.cinema.maRap = :cinemaId AND " + UPCOMING + " "
                        +
                        "ORDER BY s.ngayChieu ASC")
        List<LocalDate> findDistinctDatesByMovieAndCinema(@Param("movieId") Integer movieId,
                        @Param("cinemaId") Integer cinemaId);

        @Query("SELECT s.maSuatChieu, s.gioBatDau, r.tenPhong " +
                        "FROM MovieScreening s JOIN s.room r " +
                        "WHERE s.movie.maPhim = :movieId AND r.cinema.maRap = :cinemaId AND s.ngayChieu = :date AND " + UPCOMING + " " +
                        "ORDER BY s.gioBatDau ASC")
        List<Object[]> findShowtimesByMovieAndCinemaAndDate(@Param("movieId") Integer movieId,
                        @Param("cinemaId") Integer cinemaId, @Param("date") LocalDate date);
}