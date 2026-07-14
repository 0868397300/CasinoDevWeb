package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameRoomEntity;
import sopvn.demo.game.service.GameRoomService;
import sopvn.demo.game.service.FishRoomService;
import sopvn.demo.game.service.GameRoomPresenceService;
import sopvn.demo.game.service.GameService;

@Controller
@RequestMapping("/admin")
public class GameRoomController {
	@Autowired
	private GameRoomService gameRoomService;
	@Autowired
	private GameService gameService;
	@Autowired
	private GameRoomPresenceService gameRoomPresenceService;
	@GetMapping("/listGameRoom")
	public String listGameRoom(int gameId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, @RequestParam String source, Model model) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			Page<GameRoomEntity> pageData = gameRoomService.getPaging(gameId, page, size);
			Map<Long, Long> activeMemberCounts = new LinkedHashMap<>();
			Map<Long, Boolean> roomHasConfig = new LinkedHashMap<>();
			for (GameRoomEntity room : pageData.getContent()) {
				if (room != null && room.getId() != null) {
					activeMemberCounts.put(room.getId(), gameRoomPresenceService.countActiveByRoom(room.getId()));
					roomHasConfig.put(room.getId(), gameRoomService.checkExistFishRoomConfig(room.getId()));
				}
			}
			model.addAttribute("roomHasConfig", roomHasConfig);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("activeMemberCounts", activeMemberCounts);
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("game", game);
			model.addAttribute("gameId", gameId);
			model.addAttribute("source", source);
			return "admin/game/gameRoom";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/roomMembers")
	public String roomMembers(@RequestParam(required = false) Long gameId, @RequestParam(required = false) Long roomId,
			@RequestParam(defaultValue = "admin") String source, Model model) {
		try {
			GameEntity game = gameId == null ? null : gameService.getGameById(gameId);
			GameRoomEntity room = roomId == null ? null : gameRoomService.getGameRoomById(roomId);
			model.addAttribute("game", game);
			model.addAttribute("room", room);
			model.addAttribute("gameId", gameId);
			model.addAttribute("roomId", roomId);
			model.addAttribute("source", source);
			model.addAttribute("members", gameRoomPresenceService.listActiveMembers(gameId, roomId));
			return "admin/game/roomMembers";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/addGameRoom")
	public String addGameRoom(long gameId, @RequestParam String source, Model model) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			boolean isFishRoom = game.getGameType().getCode().equalsIgnoreCase("FISH_ARCADE");
			model.addAttribute("isFishRoom", isFishRoom);
			model.addAttribute("game", game);
			model.addAttribute("source", source);
			return "admin/game/addGameRoom";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/gameRoomDetail")
	public String editGameRoom(long id, @RequestParam String source, Model model) {
		try {
			GameRoomEntity gameRoom = gameRoomService.getGameRoomById(id);
			boolean hasConfig = gameRoomService.checkExistFishRoomConfig(id);
			model.addAttribute("hasConfig", hasConfig);
			model.addAttribute("gameRoom", gameRoom);
			model.addAttribute("source", source);
			return "admin/game/gameRoomDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@PostMapping("/newGameRoom")
	public String newGameRoom(GameRoomEntity item, RedirectAttributes rdra, @RequestParam("gameId") Long gameId,
			@RequestParam(value = "status", required = false) String status, @RequestParam String source) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			item.setGame(game);
			if (game.getGameType().getId() == 6) {
				item.setStatus("MAINTENANCE");
			} else {
				if (status == null) {
					item.setStatus("MAINTENANCE");
				} else {
					item.setStatus("ACTIVE");
				}
			}
			if (item.getMaxBet() <= item.getMinBet()) {
				rdra.addFlashAttribute("message", "Max bet must be higher than min bet !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameRoom?gameId=" + gameId + "&source=" + source;
			}
			int result = gameRoomService.AddGameRoom(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add game room success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
			} else if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameRoom?gameId=" + gameId + "&source=" + source;
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameRoom?gameId=" + gameId + "&source=" + source;
			}
			return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/deleteGameRoom")
	public String deleteGameRoom(@RequestParam("gameId") Long gameId, @RequestParam("id") long id,
			@RequestParam String source, RedirectAttributes rdra) {
		try {
			int result = gameRoomService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete game room success !");
				rdra.addFlashAttribute("type", "success");
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Cannot delete because this room is being used!");
				rdra.addFlashAttribute("type", "error");
			} else if (result == 0) {
				rdra.addFlashAttribute("message", "Cannot delete game room because related data exists.");
				rdra.addFlashAttribute("type", "error");
			} else if (result == -1) {
				rdra.addFlashAttribute("message", "Game room not found !");
				rdra.addFlashAttribute("type", "error");
			} else {
				rdra.addFlashAttribute("message", "Delete game room failed !");
				rdra.addFlashAttribute("type", "error");
			}
			return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@PostMapping("/updateGameRoom")
	public String updateGameRoom(@RequestParam("id") long id, GameRoomEntity item,
			@RequestParam(value = "status", required = false) String status, @RequestParam String source,
			RedirectAttributes rdra) {
		try {
			if (status == null) {
				item.setStatus("MAINTENANCE");
			} else {
				item.setStatus("ACTIVE");
			}
			if ("ACTIVE".equals(item.getStatus())) {
				boolean valid = gameRoomService.checkExistFishRoomConfig(id);
				if (!valid) {
					rdra.addFlashAttribute("message", "Fish Room configuration is required before activation.");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameRoomDetail?id=" + id + "&source=" + source;
				}
			}
			if (item.getMaxBet() <= item.getMinBet()) {
				rdra.addFlashAttribute("message", "Max bet must be higher than min bet !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameRoomDetail?id=" + id + "&source=" + source;
			}
			int result = gameRoomService.update(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game room success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameRoom?gameId=" + item.getGame().getId() + "&source=" + source;
			} else if (result == -1) {
				rdra.addFlashAttribute("message", "Game room not found !");
				rdra.addFlashAttribute("type", "error");
			} else if (result == 3) {
				rdra.addFlashAttribute("message", "Room code already exist !");
				rdra.addFlashAttribute("type", "error");
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
			}
			return "redirect:/admin/gameRoomDetail?id=" + id + "&source=" + source;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

}