package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.HomeDTO;
import com.example.project_web_cinema.dto.MovieDTO;
import com.example.project_web_cinema.entity.movie.Movie;
import com.example.project_web_cinema.entity.movie.TrangThaiPhim;
import com.example.project_web_cinema.entity.moviescreening.MovieScreening;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.MovieScreeningRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class MovieService {
    private final MovieRepository movieRepository;
    private final MovieScreeningRepository movieScreeningRepository;

    public MovieService(MovieRepository movieRepository, MovieScreeningRepository movieScreeningRepository) {
        this.movieRepository = movieRepository;
        this.movieScreeningRepository = movieScreeningRepository;
    }

    public Map<String, List<Movie>> getMegaMenuData() {
        Map<String, List<Movie>> menuData = new HashMap<>();
        menuData.put("dangChieu", getMoviesForTab(TrangThaiPhim.DangChieu));
        menuData.put("sapChieu", getMoviesForTab(TrangThaiPhim.SapChieu));
        menuData.put("online", getMoviesForTab(TrangThaiPhim.Online));
        return menuData;
    }

    public List<Movie> getMoviesForTab(TrangThaiPhim trangThai) {
        // Đẩy thẳng xử lý xuống Database bằng SQL LIMIT 4, tốc độ truy vấn sẽ tăng cực
        // nhanh
        return movieRepository.findTop4ByTrangThaiOrderByNgayKhoiChieuDesc(trangThai);
    }

    public Page<Movie> getMoviesList(TrangThaiPhim trangThai, String search, String quocGia, Integer doTuoi, int page) {
        return getMoviesList(trangThai, search, quocGia, doTuoi, null, page);
    }

    /** Lọc phim: tên hoặc đạo diễn (không phân biệt dấu), quốc gia (chứa), độ tuổi, thể loại. */
    public Page<Movie> getMoviesList(TrangThaiPhim trangThai, String search, String quocGia, Integer doTuoi,
            String theLoai, int page) {
        List<Movie> rawMovies = movieRepository.findByTrangThai(trangThai);
        List<Movie> filtered = rawMovies.stream()
                .filter(m -> com.example.project_web_cinema.util.TextSearch.matches(search, m.getTenPhim(), m.getDaoDien()))
                .filter(m -> com.example.project_web_cinema.util.TextSearch.matches(quocGia, m.getQuocGia()))
                .filter(m -> theLoai == null || theLoai.isBlank() || (m.getDsTheLoai() != null
                        && m.getDsTheLoai().stream().anyMatch(c -> theLoai.equals(c.getTenLoai()))))
                .filter(m -> doTuoi == null || m.getDoTuoi() == null || m.getDoTuoi().equals(doTuoi))
                .collect(Collectors.toList());
        // Phim sắp chiếu hiển thị theo dòng thời gian: ngày khởi chiếu gần nhất trước, chưa có ngày xếp cuối
        if (trangThai == TrangThaiPhim.SapChieu) {
            filtered.sort(java.util.Comparator.comparing(Movie::getNgayKhoiChieu,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
        }

        int pageSize = 12;
        int start = (page - 1) * pageSize;
        int end = Math.min(start + pageSize, filtered.size());
        List<Movie> pageContent = start <= end ? filtered.subList(start, end) : new ArrayList<>();
        return new PageImpl<>(pageContent, PageRequest.of(page - 1, pageSize), filtered.size());
    }

    /** Các thể loại có trong danh sách phim của một trạng thái (cho ô lọc thể loại). */
    public List<String> getGenres(TrangThaiPhim trangThai) {
        return movieRepository.findByTrangThai(trangThai).stream()
                .filter(m -> m.getDsTheLoai() != null)
                .flatMap(m -> m.getDsTheLoai().stream().map(c -> c.getTenLoai()))
                .filter(java.util.Objects::nonNull).distinct().sorted().toList();
    }

    /** Tìm phim trên toàn bộ kho (trừ phim ngừng chiếu), nhóm theo trạng thái. */
    public Map<TrangThaiPhim, List<Movie>> searchAll(String query, String theLoai) {
        Map<TrangThaiPhim, List<Movie>> out = new java.util.LinkedHashMap<>();
        for (TrangThaiPhim st : List.of(TrangThaiPhim.DangChieu, TrangThaiPhim.SapChieu, TrangThaiPhim.Online)) {
            List<Movie> found = movieRepository.findByTrangThai(st).stream()
                    .filter(m -> com.example.project_web_cinema.util.TextSearch.matches(query, m.getTenPhim(), m.getDaoDien(), m.getQuocGia()))
                    .filter(m -> theLoai == null || theLoai.isBlank() || (m.getDsTheLoai() != null
                            && m.getDsTheLoai().stream().anyMatch(c -> theLoai.equals(c.getTenLoai()))))
                    .toList();
            if (!found.isEmpty()) out.put(st, found);
        }
        return out;
    }

    public Map<LocalDate, List<MovieScreening>> getGroupedShowtimes(Integer maPhim) {
        Movie movie = movieRepository.findById(maPhim).orElse(null);
        if (movie == null)
            return new TreeMap<>();

        List<MovieScreening> screenings = movieScreeningRepository
                .findShowtimesWithFilters(movie.getTenPhim(), null, PageRequest.of(0, 100)).getContent();

        return screenings.stream()
                .filter(s -> s.getNgayChieu() != null && !s.getNgayChieu().isBefore(LocalDate.now()))
                .collect(Collectors.groupingBy(MovieScreening::getNgayChieu, TreeMap::new, Collectors.toList()));
    }

    // ==========================================
    // CÁC API MỚI CHO TRANG CHI TIẾT PHIM (AJAX)
    // ==========================================

    public List<MovieDTO> getRelatedMovies(Integer maPhim, String quocGia) {
        return movieRepository.findRelatedMovies(maPhim, quocGia, PageRequest.of(0, 4))
                .getContent().stream().map(movie -> MovieDTO.builder()
                        .maPhim(movie.getMaPhim())
                        .tenPhim(movie.getTenPhim())
                        .poster(movie.getPoster())
                        .trangThai(movie.getTrangThai())
                        .build())
                .collect(Collectors.toList());
    }

    public List<Map<String, Object>> getCinemasForMovie(Integer maPhim) {
        List<Object[]> results = movieScreeningRepository.findDistinctCinemasByMovieId(maPhim);
        return results.stream().map(row -> {
            Map<String, Object> map = new HashMap<>();
            map.put("maRap", row[0]);
            map.put("tenRap", row[1]);
            return map;
        }).collect(Collectors.toList());
    }

    public List<Map<String, Object>> getDatesForMovie(Integer maPhim, Integer cinemaId) {
        List<LocalDate> dates = movieScreeningRepository.findDistinctDatesByMovieAndCinema(maPhim, cinemaId);
        return dates.stream().map(date -> {
            Map<String, Object> map = new HashMap<>();
            map.put("date", date.toString());

            String display = "";
            if (date.equals(LocalDate.now())) {
                display = "Hôm nay, ";
            } else if (date.equals(LocalDate.now().plusDays(1))) {
                display = "Ngày mai, ";
            }
            display += date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"));

            map.put("displayDate", display);
            return map;
        }).collect(Collectors.toList());
    }

    public List<Map<String, Object>> getShowtimesForMovie(Integer maPhim, Integer cinemaId, String dateStr) {
        LocalDate date = LocalDate.parse(dateStr);
        List<Object[]> results = movieScreeningRepository.findShowtimesByMovieAndCinemaAndDate(maPhim, cinemaId, date);
        LocalTime now = LocalTime.now();
        boolean isToday = date.equals(LocalDate.now());

        return results.stream()
                .filter(row -> !isToday || ((LocalTime) row[1]).isAfter(now))
                .map(row -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("maSuatChieu", row[0]);
                    map.put("gioBatDau", row[1].toString().substring(0, 5));
                    map.put("tenPhong", row[2]);
                    return map;
                }).collect(Collectors.toList());
    }

    public Optional<Movie> findById(Integer id) {
        return movieRepository.findById(id);
    }

    public List<MovieDTO> getMoviesDangChieu() {
        return movieRepository.findByTrangThai(TrangThaiPhim.DangChieu)
                .stream()
                .map(movie -> MovieDTO.builder()
                        .maPhim(movie.getMaPhim())
                        .tenPhim(movie.getTenPhim())
                        .poster(movie.getPoster())
                        .trangThai(movie.getTrangThai())
                        .build())
                .toList();
    }

    public List<MovieDTO> getMoviesSapChieu() {
        return movieRepository.findByTrangThai(TrangThaiPhim.SapChieu)
                .stream()
                .map(movie -> MovieDTO.builder()
                        .maPhim(movie.getMaPhim())
                        .tenPhim(movie.getTenPhim())
                        .poster(movie.getPoster())
                        .trangThai(movie.getTrangThai())
                        .build())
                .toList();
    }

    public List<MovieDTO> getMoviesNgungChieu() {
        return movieRepository.findByTrangThai(TrangThaiPhim.NgungChieu)
                .stream()
                .map(movie -> MovieDTO.builder()
                        .maPhim(movie.getMaPhim())
                        .tenPhim(movie.getTenPhim())
                        .poster(movie.getPoster())
                        .trangThai(movie.getTrangThai())
                        .build())
                .toList();
    }

    public List<MovieDTO> getAllMovies() {
        return movieRepository.findAll()
                .stream()
                .map(movie -> MovieDTO.builder()
                        .maPhim(movie.getMaPhim())
                        .tenPhim(movie.getTenPhim())
                        .poster(movie.getPoster())
                        .trangThai(movie.getTrangThai())
                        .build())
                .toList();
    }

    public long countAllMovies() {
        return movieRepository.count();
    }
}
