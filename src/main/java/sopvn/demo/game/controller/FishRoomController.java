package sopvn.demo.game.controller;

import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.game.entity.FishRoomEntity;
import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.entity.GameRoomEntity;
import sopvn.demo.game.service.FishRoomService;
import sopvn.demo.game.service.GameRoomService;
import sopvn.demo.game.util.FileUtility;

@Controller
@RequestMapping("/admin")
public class FishRoomController {
	@Autowired
	private FishRoomService fishRoomService;
	@Autowired
	private GameRoomService gameRoomService;

	@GetMapping("/addFishRoomConfig")
	public String addFishRoomConfig(long roomId, long gameId, Model model, String source) {
		try {
			GameRoomEntity item = gameRoomService.getGameRoomById(roomId);
			model.addAttribute("gameRoom", item);
			model.addAttribute("gameId", gameId);
			model.addAttribute("source", source);
			return "admin/game/addFishRoomConfig";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@PostMapping("/newFishRoomConfig")
	public String newGameRoom(FishRoomEntity item, RedirectAttributes rdra, @RequestParam("gameId") Long gameId,
			@RequestParam("roomId") Long roomId, @RequestParam String source) {
		try {
			item.setAutoFireEnabled(true);
			item.setDrillBulletEnabled(true);
			item.setFreezeSkillEnabled(true);
			item.setFuryModeEnabled(true);
			item.setLightningSkillEnabled(true);
			item.setLockTargetEnabled(true);
			item.setCreatedAt(LocalDateTime.now());
			item.setUpdatedAt(LocalDateTime.now());
			if (item.getMaxCannonLevel()<= item.getMinCannonLevel()) {
				rdra.addFlashAttribute("message", "Max cannon level must be higher than min cannon level !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addFishRoomConfig?roomId=" + roomId + "&gameId=" + gameId + "&source=" + source;
			}
			GameRoomEntity room = gameRoomService.getGameRoomById(roomId);
			item.setGameRoom(room);
			int result = fishRoomService.Add(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add fish room config success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Scene Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addFishRoomConfig?roomId=" + roomId + "&gameId=" + gameId + "&source=" + source;
			} else if (result == 3) {
				rdra.addFlashAttribute("message", "Scene Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addFishRoomConfig?roomId=" + roomId + "&gameId=" + gameId + "&source=" + source;
			}
			return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/fishRoomConfig")
	public String fishRoomConfig(long gameId, long roomId, Model model, String source) {
		try {
			model.addAttribute("fishRoomConfig", fishRoomService.getFishRoomByRoomId(roomId));
			model.addAttribute("gameId", gameId);
			model.addAttribute("source", source);
			return "admin/game/fishRoomConfigDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/updateFishRoom")
	public String updateFishRoom(FishRoomEntity item, RedirectAttributes rdra,@RequestParam("gameId") Long gameId,
			@RequestParam String source) {
		try {
			long roomId = item.getGameRoom().getId();
			item.setAutoFireEnabled(true);
			item.setDrillBulletEnabled(true);
			item.setFreezeSkillEnabled(true);
			item.setFuryModeEnabled(true);
			item.setLightningSkillEnabled(true);
			item.setLockTargetEnabled(true);
			item.setCreatedAt(LocalDateTime.now());
			item.setUpdatedAt(LocalDateTime.now());
			if (item.getMaxCannonLevel()<= item.getMinCannonLevel()) {
				rdra.addFlashAttribute("message", "Max cannon level must be higher than min cannon level !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/fishRoomConfig?gameId=" + gameId + "&roomId=" + roomId  + "&source=" + source;
			}
			int result = fishRoomService.update(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Update fish room config success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameRoom?gameId=" + gameId + "&source=" + source;
			}
			if (result == 2) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/fishRoomConfig?gameId=" + gameId + "&roomId=" + roomId  + "&source=" + source;
			} else if (result == 3) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/fishRoomConfig?gameId=" + gameId + "&roomId=" + roomId  + "&source=" + source;
			}

		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}

		return "redirect:/admin/error";
	}
}
