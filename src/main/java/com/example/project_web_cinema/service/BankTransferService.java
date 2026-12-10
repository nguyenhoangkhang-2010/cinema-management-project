package com.example.project_web_cinema.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * Chuyển khoản qua mã VietQR (chuẩn EMVCo của NAPAS): app ngân hàng, MoMo, ZaloPay... quét được.
 * Mã được dựng ngay tại server từ cấu hình tài khoản nhận tiền của rạp, không gọi dịch vụ ngoài.
 * Hệ thống KHÔNG tự biết tiền đã về: nhân viên đối chiếu sao kê theo nội dung chuyển khoản
 * (ví dụ "AS36") rồi bấm xác nhận trong trang quản trị.
 */
@Service
public class BankTransferService {

    private final String bankBin;
    private final String bankName;
    private final String accountNo;
    private final String accountName;
    private final int holdMinutes;
    private final int counterCutoffMinutes;

    public BankTransferService(
            @Value("${app.payment.bank-bin:}") String bankBin,
            @Value("${app.payment.bank-name:}") String bankName,
            @Value("${app.payment.account-no:}") String accountNo,
            @Value("${app.payment.account-name:}") String accountName,
            @Value("${app.payment.transfer-hold-minutes:15}") int holdMinutes,
            @Value("${app.payment.counter-cutoff-minutes:30}") int counterCutoffMinutes) {
        this.bankBin = bankBin == null ? "" : bankBin.trim();
        this.bankName = bankName == null ? "" : bankName.trim();
        this.accountNo = accountNo == null ? "" : accountNo.trim();
        this.accountName = accountName == null ? "" : accountName.trim();
        this.holdMinutes = holdMinutes;
        this.counterCutoffMinutes = counterCutoffMinutes;
    }

    /** Chỉ bật chuyển khoản khi đã cấu hình đủ ngân hàng (mã BIN 6 số) và số tài khoản. */
    public boolean isEnabled() {
        return bankBin.matches("[0-9]{6}") && accountNo.matches("[0-9A-Za-z]{4,19}");
    }

    public String getBankName() { return bankName; }
    public String getAccountNo() { return accountNo; }
    public String getAccountName() { return accountName; }
    /** Số phút giữ ghế cho đơn chuyển khoản kể từ lúc đặt. */
    public int getHoldMinutes() { return holdMinutes; }
    /** Đơn trả tại quầy được giữ đến trước giờ chiếu bấy nhiêu phút. */
    public int getCounterCutoffMinutes() { return counterCutoffMinutes; }

    /** Nội dung chuyển khoản dùng để đối chiếu sao kê. */
    public String transferNote(Integer maDatVe) {
        return "AS" + maDatVe;
    }

    /** Chuỗi VietQR động (có sẵn số tiền và nội dung). */
    public String vietQrPayload(long amount, String note) {
        if (!isEnabled()) throw new IllegalStateException("Chưa cấu hình tài khoản nhận chuyển khoản");
        String merchant = tlv("00", "A000000727")
                + tlv("01", tlv("00", bankBin) + tlv("01", accountNo))
                + tlv("02", "QRIBFTTA");
        String body = tlv("00", "01")
                + tlv("01", "12")
                + tlv("38", merchant)
                + tlv("53", "704")
                + tlv("54", Long.toString(amount))
                + tlv("58", "VN")
                + tlv("62", tlv("08", note))
                + "6304";
        return body + crc16(body);
    }

    private static String tlv(String id, String value) {
        int len = value.getBytes(StandardCharsets.UTF_8).length;
        return id + (len < 10 ? "0" : "") + len + value;
    }

    /** CRC-16/CCITT-FALSE (đa thức 0x1021, giá trị đầu 0xFFFF), in hoa 4 ký tự. */
    private static String crc16(String s) {
        int crc = 0xFFFF;
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) : (crc << 1);
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
