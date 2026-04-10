package sopvn.demo.game.util;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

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
			String folderUpload = System.getProperty("user.dir") + "/" + foldername;
			File dir = new File(folderUpload);
			if (!dir.exists()) {
				dir.mkdirs();
			}
			String fileName = System.currentTimeMillis() + file.getOriginalFilename();
			String strPath = String.format("%s/%s", folderUpload, fileName);
			// Resize theo loai anh
			if (foldername.toLowerCase().contains("icon") || foldername.toLowerCase().contains("logos")
					|| foldername.toLowerCase().contains("thumbnail")) {
				// icon nho
				Thumbnails.of(file.getInputStream()).size(256, 256).toFile(strPath);
			} else {
				// default
				Thumbnails.of(file.getInputStream()).size(800, 800).toFile(strPath);
			}
			return fileName;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "";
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

	        if (fileName == null || fileName.isBlank()) {
	            return;
	        }

	        Path pathFile = Path.of(System.getProperty("user.dir"), folderName, fileName);

	        if (Files.exists(pathFile) && Files.isRegularFile(pathFile)) {
	            Files.delete(pathFile);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	}
}
