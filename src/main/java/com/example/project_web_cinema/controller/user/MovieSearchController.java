package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.entity.movie.TrangThaiPhim;
import com.example.project_web_cinema.service.MovieService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Tìm phim trên toàn bộ kho: đang chiếu, sắp chiếu và phim online. */
@Controller
@RequiredArgsConstructor
public class MovieSearchController {

    private final MovieService movieService;

    @GetMapping("/search")
    public String search(@RequestParam(required = false) String q, @RequestParam(required = false) String theLoai, Model model) {
        boolean hasQuery = (q != null && !q.isBlank()) || (theLoai != null && !theLoai.isBlank());
        model.addAttribute("q", q);
        model.addAttribute("theLoai", theLoai);
        model.addAttribute("hasQuery", hasQuery);
        model.addAttribute("results", hasQuery ? movieService.searchAll(q, theLoai) : java.util.Map.of());
        List<String> genres = new ArrayList<>(Stream.of(TrangThaiPhim.DangChieu, TrangThaiPhim.SapChieu, TrangThaiPhim.Online)
                .flatMap(st -> movieService.getGenres(st).stream()).distinct().sorted().toList());
        model.addAttribute("genres", genres);
        return "user/search";
    }
}
