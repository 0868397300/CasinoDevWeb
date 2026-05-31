package sopvn.demo.game.controller;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin")
public class GameRoomController {
	@GetMapping("/gameRoom")
	public String listGameRoom() {
		return "admin/game/gameRoom";
	}
	@GetMapping("/gameRoomDetail")
	public String gameRoomDetail() {
		return "admin/game/gameRoomDetail";
	}
	
}
