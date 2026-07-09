package sopvn.demo.mobile.realtime.dto;

public record MobileRealtimeTestPublishResponse(
        String topic,
        String type,
        String message,
        String publishedAt
) {}