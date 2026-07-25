package sopvn.demo.game.crash.service;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
public class CrashEngine {

    /**
     * Sinh crash point theo thuật toán Provably Fair (chuẩn Crash game)
     * @param serverSeed - Seed server (lưu trong DB)
     * @param clientSeed - Seed client (có thể random mỗi round)
     * @param nonce      - Số thứ tự round
     * @return crash point (ví dụ: 2.45)
     */
    public BigDecimal generateCrashPoint(String serverSeed, String clientSeed, long nonce) {
        return generateCrashPoint(serverSeed, clientSeed, nonce, new BigDecimal("0.99"));
    }

    public BigDecimal generateCrashPoint(String serverSeed,
                                         String clientSeed,
                                         long nonce,
                                         BigDecimal houseFactor) {
        try {
            String combined = serverSeed + "-" + clientSeed + "-" + nonce;
            byte[] hash = sha256(combined);

            // Lấy 4 byte đầu tiên để tính crash point
            long h = ((long) (hash[0] & 0xFF) << 24) |
                     ((long) (hash[1] & 0xFF) << 16) |
                     ((long) (hash[2] & 0xFF) << 8) |
                     (hash[3] & 0xFF);

            // House factor được snapshot theo ván; thay đổi admin giữa vòng
            // không thể làm đổi crash point của ván đã tạo.
            double e = (double) h / 0xFFFFFFFFL;
            double factor = houseFactor == null ? 0.99 : houseFactor.doubleValue();
            factor = Math.max(0.01, Math.min(1.0, factor));
            double crashPoint = Math.max(1.00, factor / (1.0 - e));

            // Làm tròn 2 chữ số thập phân
            return BigDecimal.valueOf(crashPoint).setScale(2, BigDecimal.ROUND_HALF_UP);

        } catch (Exception e) {
            return BigDecimal.valueOf(1.00); // fallback
        }
    }

    private byte[] sha256(String input) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return digest.digest(input.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Sinh hash để kiểm tra công bằng sau này
     */
    public String generateHash(String serverSeed) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(serverSeed.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            return "";
        }
    }
}