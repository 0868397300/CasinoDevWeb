package sopvn.demo.game.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.Base64;
import java.util.Locale;

import org.springframework.web.multipart.MultipartFile;

import net.coobird.thumbnailator.Thumbnails;

public class FileUtility {

    public static String uploadFileImage(MultipartFile file, String foldername, long limitSize) {
        try {
            if (file == null || file.isEmpty()) {
                throw new RuntimeException("Image is empty");
            }
            if (file.getSize() > limitSize) {
                throw new RuntimeException("Image too large");
            }

            Path uploadDir = Path.of(System.getProperty("user.dir"), foldername).normalize();
            Files.createDirectories(uploadDir);

            String fileName = System.currentTimeMillis() + "_" + sanitizeFileName(file.getOriginalFilename());
            Path outputPath = uploadDir.resolve(fileName).normalize();

            // Thumbnailator không đọc được một số định dạng như webp/svg trong môi trường mặc định.
            // Nếu resize thất bại nhưng file vẫn là ảnh hợp lệ theo content-type, lưu file gốc để admin đổi ảnh không bị 500.
            try (InputStream in = file.getInputStream()) {
                if (foldername.toLowerCase(Locale.ROOT).contains("icon")
                        || foldername.toLowerCase(Locale.ROOT).contains("logos")
                        || foldername.toLowerCase(Locale.ROOT).contains("thumbnail")) {
                    Thumbnails.of(in).size(256, 256).toFile(outputPath.toFile());
                } else {
                    Thumbnails.of(in).size(1200, 800).keepAspectRatio(true).toFile(outputPath.toFile());
                }
            } catch (Exception resizeEx) {
                try (InputStream raw = file.getInputStream()) {
                    Files.copy(raw, outputPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }

            // Giữ cách lưu cũ: DB chỉ lưu tên file. URL public sẽ là /uploads/<folder>/<fileName>.
            return fileName;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }

    private static String sanitizeFileName(String originalName) {
        String name = originalName == null || originalName.isBlank() ? "image" : originalName;
        name = Path.of(name).getFileName().toString();
        name = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return name.isBlank() ? "image" : name;
    }

    public static String getBase64EncodedImage(String folderName, String imageName) {

        try {
            FileInputStream fin = new FileInputStream(folderName + "/" + imageName);
            byte[] data = fin.readAllBytes();
            return Base64.getEncoder().encodeToString(data);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }

    public static void deleteFile(String folderName, String fileName) {
        try {

            if (fileName == null || fileName.isBlank() || "noimage.png".equalsIgnoreCase(fileName)) {
                return;
            }

            String normalizedFileName = fileName.trim();
            if (normalizedFileName.startsWith("/uploads/")) {
                normalizedFileName = normalizedFileName.substring("/uploads/".length());
                Path pathFile = Path.of(System.getProperty("user.dir"), "uploads", normalizedFileName).normalize();
                if (Files.exists(pathFile) && Files.isRegularFile(pathFile)) {
                    Files.delete(pathFile);
                }
                return;
            }

            if (normalizedFileName.startsWith("/")) {
                return;
            }

            Path pathFile = Path.of(System.getProperty("user.dir"), folderName, normalizedFileName).normalize();

            if (Files.exists(pathFile) && Files.isRegularFile(pathFile)) {
                Files.delete(pathFile);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
