/**
 * File: CheckinSecurityUtil.java
 * Muc dich: Tien ich ky va xac thuc ma QR Check-in an toan bang HMAC-SHA256 chong gia mao va IDOR.
 */
package com.sportbooking.bookingservice.baomat;

import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;

@Component
public class CheckinSecurityUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static volatile String activeSecret = resolveDefaultSecret();

    public CheckinSecurityUtil(
            @Value("${checkin.hmac-secret:${internal.api-key:sport-internal-secret-key-2026-very-secure}}") String secret) {
        if (secret != null && !secret.isBlank()) {
            activeSecret = secret;
        }
    }

    private static String resolveDefaultSecret() {
        String env = System.getenv("CHECKIN_HMAC_SECRET");
        if (env != null && !env.isBlank()) return env;
        String internal = System.getenv("INTERNAL_API_KEY");
        if (internal != null && !internal.isBlank()) return internal;
        return "sport-internal-secret-key-2026-very-secure";
    }

    public static String taoMaCheckin(Long bookingId, Long customerId, LocalDate bookingDate) {
        if (bookingId == null || customerId == null) {
            return "SPORT-CHECKIN-INVALID";
        }
        long expiryEpoch = (bookingDate != null)
                ? bookingDate.plusDays(1).atTime(23, 59, 59).toEpochSecond(ZoneOffset.UTC)
                : Instant.now().plusSeconds(86400 * 2).getEpochSecond();

        String payload = bookingId + ":" + customerId + ":" + expiryEpoch;
        String signature = tinhHmac(payload, activeSecret);

        return "SPORT-CHECKIN." + bookingId + "." + customerId + "." + expiryEpoch + "." + signature;
    }

    public static ThongTinCheckin xacThucMaCheckin(String token) {
        if (token == null || token.isBlank()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Mã QR check-in không được để trống.");
        }

        if (token.startsWith("SPORT-CHECKIN.")) {
            String[] parts = token.split("\\.");
            if (parts.length >= 5) {
                try {
                    Long bookingId = Long.parseLong(parts[1]);
                    Long customerId = Long.parseLong(parts[2]);
                    long expiry = Long.parseLong(parts[3]);
                    String clientSig = parts[4].toLowerCase(Locale.ROOT);

                    if (Instant.now().getEpochSecond() > expiry) {
                        throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "TOKEN_EXPIRED", "Mã QR check-in đã hết hạn sử dụng.");
                    }

                    String payload = bookingId + ":" + customerId + ":" + expiry;
                    String expectedSig = tinhHmac(payload, activeSecret);

                    if (!MessageDigest.isEqual(
                            expectedSig.getBytes(StandardCharsets.UTF_8),
                            clientSig.getBytes(StandardCharsets.UTF_8))) {
                        throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_SIGNATURE", "Chữ ký mã QR không hợp lệ hoặc đã bị chỉnh sửa.");
                    }

                    return new ThongTinCheckin(bookingId, customerId);
                } catch (NumberFormatException ex) {
                    throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_TOKEN_FORMAT", "Định dạng mã QR check-in không hợp lệ.");
                }
            }
        }

        throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_TOKEN_FORMAT", "Định dạng mã QR check-in không hợp lệ.");
    }

    private static String tinhHmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] hmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(hmac.length, 12); i++) {
                sb.append(String.format("%02x", hmac[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Khong the tinh chu ky HMAC-SHA256 cho ma QR check-in", e);
        }
    }

    public record ThongTinCheckin(Long bookingId, Long customerId) {}
}
