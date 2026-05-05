package sopvn.demo.game.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class GameRealtimePublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public GameRealtimePublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishBaccaratTables(Object payload) {
        messagingTemplate.convertAndSend("/topic/baccarat/tables", payload);
    }

    public void publishBaccaratRoom(String roomCode, Object payload) {
        messagingTemplate.convertAndSend("/topic/baccarat/room/" + roomCode, payload);
    }

    public void publishTaiXiuRooms(Object payload) {
        messagingTemplate.convertAndSend("/topic/taixiu/rooms", payload);
    }

    public void publishTaiXiuRoom(String roomCode, Object payload) {
        messagingTemplate.convertAndSend("/topic/taixiu/room/" + roomCode, payload);
    }

    public void publishFishRooms(Object payload) {
        messagingTemplate.convertAndSend("/topic/fish/rooms", payload);
    }

    public void publishFishRoom(String roomCode, Object payload) {
        messagingTemplate.convertAndSend("/topic/fish/room/" + roomCode, payload);
    }
}
