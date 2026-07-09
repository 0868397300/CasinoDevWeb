package sopvn.demo.mobile.realtime.dto;

public record MobileRealtimeTestPublishRequest(
        String topic,
        String message
) {
    public String normalizedTopic(Long userId) {
        String value = topic == null ? "" : topic.trim();

        if (value.isBlank()) {
            return "/topic/mobile/test/" + userId;
        }

        if (!value.startsWith("/topic/")) {
            return "/topic/mobile/test/" + userId;
        }

        return value;
    }

    public String normalizedMessage() {
        String value = message == null ? "" : message.trim();
        return value.isBlank() ? "Mobile realtime test" : value;
    }
}