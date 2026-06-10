package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.FishRoomEntity;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.service.FishRoomService;
import sopvn.demo.game.service.GameService;

@Controller
@RequestMapping("/admin")
public class FishRoomController {
	@Autowired
	private FishRoomService fishRoomService;
	@Autowired
	private GameService gameService;
	
}
