package com.example.project_web_cinema.unit;

import com.example.project_web_cinema.entity.account.LoaiTaiKhoan;
import com.example.project_web_cinema.service.BankTransferService;
import com.example.project_web_cinema.service.MembershipService;
import com.example.project_web_cinema.service.SeatHoldService;
import com.example.project_web_cinema.util.TextSearch;
import com.example.project_web_cinema.util.TicketToken;
import com.example.project_web_cinema.util.XlsxWriter;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Kiểm thử đơn vị cho các quy tắc nghiệp vụ không cần cơ sở dữ liệu. */
class BusinessRulesTest {

    // ---------- Mã vé QR ----------
    private final TicketToken token = new TicketToken("0123456789abcdef0123456789abcdef-test-secret");

    @Test
    void ticketTokenRoundTrips() {
        String t = token.sign(35);
        assertTrue(t.startsWith("AS35."));
        assertEquals(35, token.verify(t));
    }

    @Test
    void ticketTokenRejectsTamperingAndOtherOrders() {
        String t = token.sign(35);
        String flipped = t.substring(0, t.length() - 1) + (t.endsWith("0") ? "1" : "0");
        assertNull(token.verify(flipped), "sửa một ký tự chữ ký phải bị từ chối");
        assertNull(token.verify(t.replace("AS35.", "AS36.")), "đổi số đơn giữ chữ ký cũ phải bị từ chối");
        assertNull(token.verify("rác"));
        assertNull(token.verify(null));
        assertNull(new TicketToken("another-secret-that-is-long-enough-32").verify(t), "khoá khác thì mã không hợp lệ");
    }

    @Test
    void ticketTokenNeedsLongSecret() {
        assertThrows(IllegalStateException.class, () -> new TicketToken("short"));
    }

    // ---------- VietQR ----------
    private final BankTransferService bank = new BankTransferService("970436", "Vietcombank", "0123456789", "CINEMA ALL STAR", 15, 30);

    @Test
    void vietQrCrcMatchesStandardCheckValue() throws Exception {
        Method crc = BankTransferService.class.getDeclaredMethod("crc16", String.class);
        crc.setAccessible(true);
        // Giá trị kiểm tra chuẩn của CRC-16/CCITT-FALSE
        assertEquals("29B1", crc.invoke(null, "123456789"));
    }

    @Test
    void vietQrPayloadCarriesBankAmountAndNote() throws Exception {
        String p = bank.vietQrPayload(160000, "AS36");
        assertTrue(p.startsWith("000201010212"));
        assertTrue(p.contains("0010A000000727"));
        assertTrue(p.contains("0006970436"));
        assertTrue(p.contains("01100123456789"));
        assertTrue(p.contains("5406160000"));
        assertTrue(p.contains("0804AS36"));
        Method crc = BankTransferService.class.getDeclaredMethod("crc16", String.class);
        crc.setAccessible(true);
        String body = p.substring(0, p.length() - 4);
        assertTrue(body.endsWith("6304"));
        assertEquals(crc.invoke(null, body), p.substring(p.length() - 4), "CRC cuối chuỗi phải khớp phần thân");
    }

    @Test
    void transferDisabledWithoutBankConfig() {
        assertFalse(new BankTransferService("", "", "", "", 15, 30).isEnabled());
        assertTrue(bank.isEnabled());
    }

    // ---------- Hạng thành viên ----------
    private final MembershipService member = new MembershipService(1_000_000, 3_000_000, 5, 10, null);

    @Test
    void tierFollowsSpendThresholds() {
        assertEquals(LoaiTaiKhoan.Thuong, member.tierFor(999_999));
        assertEquals(LoaiTaiKhoan.VIP, member.tierFor(1_000_000));
        assertEquals(LoaiTaiKhoan.VIP, member.tierFor(2_999_999));
        assertEquals(LoaiTaiKhoan.VIP_Pro, member.tierFor(3_000_000));
    }

    @Test
    void tierDiscountIsRounded() {
        assertEquals(0, member.tierDiscount(LoaiTaiKhoan.Thuong, 160_000));
        assertEquals(8_000, member.tierDiscount(LoaiTaiKhoan.VIP, 160_000));
        assertEquals(16_000, member.tierDiscount(LoaiTaiKhoan.VIP_Pro, 160_000));
    }

    // ---------- Giữ ghế ----------
    @Test
    void seatHeldByOneCustomerIsBlockedForOthers() {
        SeatHoldService holds = new SeatHoldService(10, 10);
        assertEquals(SeatHoldService.Result.OK, holds.hold(21, 5, "a@x.vn"));
        assertEquals(SeatHoldService.Result.OK, holds.hold(21, 5, "A@X.VN"), "cùng người (khác hoa thường) giữ lại được");
        assertEquals(SeatHoldService.Result.TAKEN, holds.hold(21, 5, "b@x.vn"));
        assertEquals(Set.of(5), holds.heldByOthers(21, "b@x.vn"));
        assertTrue(holds.heldByOthers(21, "a@x.vn").isEmpty());
        assertThrows(RuntimeException.class, () -> holds.assertFree(21, List.of(5), "b@x.vn"));
        holds.release(21, 5, "b@x.vn");
        assertEquals(SeatHoldService.Result.TAKEN, holds.hold(21, 5, "b@x.vn"), "người khác không nhả được ghế của mình");
        holds.release(21, 5, "a@x.vn");
        assertEquals(SeatHoldService.Result.OK, holds.hold(21, 5, "b@x.vn"));
    }

    @Test
    void oneCustomerCannotHoldMoreThanEightSeats() {
        SeatHoldService holds = new SeatHoldService(10, 10);
        for (int s = 1; s <= SeatHoldService.MAX_PER_OWNER; s++) {
            assertEquals(SeatHoldService.Result.OK, holds.hold(21, s, "a@x.vn"));
        }
        assertEquals(SeatHoldService.Result.LIMIT, holds.hold(21, 99, "a@x.vn"));
        assertEquals(SeatHoldService.Result.OK, holds.hold(22, 99, "a@x.vn"), "giới hạn tính riêng từng suất");
    }

    @Test
    void checkoutHoldIsAllOrNothing() {
        SeatHoldService holds = new SeatHoldService(10, 10);
        holds.hold(21, 2, "b@x.vn");
        assertThrows(RuntimeException.class, () -> holds.holdForCheckout(21, List.of(1, 2), "a@x.vn"));
        assertTrue(holds.heldBy(21, "a@x.vn").isEmpty(), "không giữ dở dang khi có ghế bị chiếm");
    }

    // ---------- Tìm kiếm không dấu ----------
    @Test
    void searchIgnoresVietnameseAccentsAndCase() {
        assertTrue(TextSearch.matches("nha ba nu", "Nhà Bà Nữ 2"));
        assertTrue(TextSearch.matches("DUONG", "Đường về nhà"));
        assertTrue(TextSearch.matches("tran thanh nha", "Nhà Bà Nữ", "Trấn Thành"), "các từ có thể nằm ở nhiều trường");
        assertFalse(TextSearch.matches("mai", "Nhà Bà Nữ"));
        assertTrue(TextSearch.matches("  ", "bất kỳ"));
        assertTrue(TextSearch.matches(null, (String) null));
    }

    // ---------- Xuất Excel ----------
    @Test
    void xlsxIsAZipWithExpectedParts() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new XlsxWriter()
                .sheet("Theo phim", List.of("Phim", "Doanh thu"), List.of(List.of("Nhà <Bà> & Nữ", 160000L)))
                .sheet("Theo/rạp?", List.of("Rạp"), List.of())
                .write(out);
        Set<String> names = new HashSet<>();
        String sheet1 = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                names.add(e.getName());
                if (e.getName().equals("xl/worksheets/sheet1.xml")) sheet1 = new String(zip.readAllBytes(), "UTF-8");
            }
        }
        assertTrue(names.containsAll(Set.of("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml")));
        assertNotNull(sheet1);
        assertTrue(sheet1.contains("Nhà &lt;Bà&gt; &amp; Nữ"), "chữ phải được thoát XML");
        assertTrue(sheet1.contains("<v>160000</v>"), "số phải được ghi là số");
    }
}
