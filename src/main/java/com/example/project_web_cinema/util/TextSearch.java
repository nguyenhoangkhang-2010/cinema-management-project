package com.example.project_web_cinema.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** So khớp chữ tiếng Việt không phân biệt dấu và hoa thường ("nha ba nu" khớp "Nhà Bà Nữ"). */
public final class TextSearch {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private TextSearch() { }

    public static String fold(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        n = MARKS.matcher(n).replaceAll("").replace('đ', 'd').replace('Đ', 'D');
        return n.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /** true nếu query rỗng, hoặc mọi từ trong query đều xuất hiện trong một trong các trường. */
    public static boolean matches(String query, String... fields) {
        String q = fold(query);
        if (q.isEmpty()) return true;
        StringBuilder all = new StringBuilder();
        for (String f : fields) all.append(' ').append(fold(f));
        String hay = all.toString();
        for (String word : q.split(" ")) {
            if (!hay.contains(word)) return false;
        }
        return true;
    }
}
