package sopvn.demo.core.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import sopvn.demo.wallet.exception.InsufficientChipsException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InsufficientChipsException.class)
    public ResponseEntity<ApiError> handleInsufficient(InsufficientChipsException ex) {
        String msg = "Không đủ chip để chơi. Cần " + ex.getRequired() + ", bạn đang có " + ex.getAvailable() + ".";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("INSUFFICIENT_CHIPS", msg));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleBadRequest(IllegalArgumentException ex) {
        String msg = ex.getMessage() == null ? "Dữ liệu không hợp lệ" : ex.getMessage();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("BAD_REQUEST", msg));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleIllegalState(IllegalStateException ex) {
        if ("UNAUTHENTICATED".equalsIgnoreCase(ex.getMessage())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError("UNAUTHENTICATED", "Bạn cần đăng nhập để chơi"));
        }
        if ("SPIN_IN_PROGRESS".equalsIgnoreCase(ex.getMessage())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ApiError("SPIN_IN_PROGRESS", "Lượt quay trước vẫn đang được xử lý. Vui lòng chờ kết quả."));
        }
        if ("IN_FREE_SPIN".equalsIgnoreCase(ex.getMessage())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ApiError("IN_FREE_SPIN", "Đang trong vòng Scatter nên không thể mua thêm."));
        }
        String msg = ex.getMessage() == null ? "Hệ thống đang bận" : ex.getMessage();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("SERVER_ERROR", msg));
    }



    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.BAD_REQUEST;
        }
        String msg = ex.getReason();
        if (msg == null || msg.isBlank()) {
            msg = ex.getMessage();
        }
        if (msg == null || msg.isBlank()) {
            msg = "Có lỗi xảy ra";
        }
        return ResponseEntity.status(status)
                .body(new ApiError(status.name(), msg));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<?> handleNotAcceptable(HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        if (isNonJsonStreamingOrMedia(request)) {
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
        }
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE)
                .body(new ApiError("NOT_ACCEPTABLE", "Không có dữ liệu phù hợp để trả về"));
    }

    @ExceptionHandler(HttpMessageNotWritableException.class)
    public ResponseEntity<?> handleNotWritable(HttpMessageNotWritableException ex, HttpServletRequest request) {
        if (isNonJsonStreamingOrMedia(request)) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        String msg = ex.getMessage() == null ? "Không thể ghi dữ liệu phản hồi" : ex.getMessage();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("SERVER_ERROR", msg));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Void> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleOther(Exception ex, HttpServletRequest request) {
        if (isNonJsonStreamingOrMedia(request)) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        String msg = ex.getMessage() == null ? "Có lỗi xảy ra" : ex.getMessage();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("SERVER_ERROR", msg));
    }

    private boolean isNonJsonStreamingOrMedia(HttpServletRequest request) {
        if (request == null) return false;
        String accept = request.getHeader("Accept");
        String contentType = request.getContentType();
        String uri = request.getRequestURI();
        return contains(accept, MediaType.TEXT_EVENT_STREAM_VALUE)
                || contains(contentType, MediaType.TEXT_EVENT_STREAM_VALUE)
                || containsPrefix(accept, "audio/")
                || containsPrefix(contentType, "audio/")
                || containsPrefix(accept, "video/")
                || containsPrefix(contentType, "video/")
                || containsPrefix(accept, "image/")
                || containsPrefix(contentType, "image/")
                || hasMediaExtension(uri);
    }

    private boolean hasMediaExtension(String uri) {
        if (uri == null) return false;
        String v = uri.toLowerCase();
        return v.endsWith(".wav")
                || v.endsWith(".mp3")
                || v.endsWith(".ogg")
                || v.endsWith(".m4a")
                || v.endsWith(".aac")
                || v.endsWith(".mp4")
                || v.endsWith(".webm")
                || v.endsWith(".png")
                || v.endsWith(".jpg")
                || v.endsWith(".jpeg")
                || v.endsWith(".gif")
                || v.endsWith(".webp")
                || v.endsWith(".svg");
    }

    private boolean contains(String value, String part) {
        return value != null && value.contains(part);
    }

    private boolean containsPrefix(String value, String prefix) {
        return value != null && value.toLowerCase().contains(prefix.toLowerCase());
    }
}
