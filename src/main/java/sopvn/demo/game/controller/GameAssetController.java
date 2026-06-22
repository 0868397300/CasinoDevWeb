package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameAssetEntity;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.service.GameAssetService;
import sopvn.demo.game.service.GameService;
import sopvn.demo.game.util.FileUtility;

@Controller
@RequestMapping("/admin")
public class GameAssetController {
	@Autowired
	private GameAssetService gameAssetService;
	@Autowired
	private GameService gameService;

	@GetMapping("/listGameAsset")
	public String listGameAsset(long gameId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "1") int size, Model model) {
		try {
			Page<GameAssetEntity> pageData = gameAssetService.getPagingByGameId(gameId, page, size);
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("gameId", gameId);
			model.addAttribute("game", game);
			return "admin/game/GameAsset";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/addGameAsset")
	public String addGameAsset(@RequestParam("gameId") long gameId, Model model) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("game", game);
			return "admin/game/addGameAsset";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("gameAsset")
	public String gameAsset(@RequestParam long id, Model model) {
		try {
			GameAssetEntity gameAsset = gameAssetService.getById(id);
			String type = gameAsset.getType();
			String folder = "BANNER".equalsIgnoreCase(type)
			        ? "/uploads/banners/"
			        : "/uploads/thumbnails/";
			model.addAttribute("imageUrl", folder + gameAsset.getUrl());
			model.addAttribute("gameAsset", gameAsset);
			model.addAttribute("gameId", gameAsset.getGame().getId());
			model.addAttribute("gameName", gameAsset.getGame().getName());
			return "admin/game/gameAssetDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/deleteGameAsset")
	public String deleteGameAsset(@RequestParam("id") Long id, @RequestParam("gameId") Long gameId,
			RedirectAttributes rdra) {
		try {
			GameAssetEntity item = gameAssetService.getById(id);
			if (item != null && item.getUrl() != null && !"noimage.png".equals(item.getUrl())) {

				if ("THUMBNAIL".equals(item.getType())) {
					FileUtility.deleteFile("uploads/thumbnails", item.getUrl());
				} else {
					FileUtility.deleteFile("uploads/banners", item.getUrl());
				}
			}
			int result = gameAssetService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete game asset success !");
				rdra.addFlashAttribute("type", "success");
			} else if (result == 0) {
				rdra.addFlashAttribute("message", "Delete fail !");
				rdra.addFlashAttribute("type", "error");
			}
			return "redirect:/admin/listGameAsset?gameId=" + gameId;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	private boolean isAllowedImage(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			return false;
		}
		String type = file.getContentType();
		if (type == null) {
			return false;
		}
		type = type.toLowerCase();
		return type.equals("image/png") || type.equals("image/jpeg") || type.equals("image/jpg")
				|| type.equals("image/webp") || type.equals("image/gif") || type.equals("image/svg+xml");
	}

	@PostMapping("/newGameAsset")
	public String newGameAsset(GameAssetEntity item, @RequestParam("gameId") Long gameId, RedirectAttributes rdra,
			@RequestParam(required = false) MultipartFile image) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			item.setGame(game);
			long limitSize = 5 * 1024 * 1024;

			// Banner
			if (image == null || image.isEmpty()) {
				item.setUrl("noimage.png");
			} else {
				if (image.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Image must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAsset?gameId=" + gameId;
				}

				if (!isAllowedImage(image)) {
					rdra.addFlashAttribute("message", "Image must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAsset?gameId=" + gameId;
				}
				String folder = "THUMBNAIL".equals(item.getType()) ? "uploads/thumbnails" : "uploads/banners";
				item.setUrl(FileUtility.uploadFileImage(image, folder, limitSize));
			}
			int result = gameAssetService.addGameAsset(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add game success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameAsset?gameId=" + gameId;
			}
			if (result == 2) {
				rdra.addFlashAttribute("message", "Sort order already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAsset?gameId=" + gameId;
			}
		} catch (Exception e) {
			e.printStackTrace();
			rdra.addFlashAttribute("message", "Upload failed! Check file or data.");
			rdra.addFlashAttribute("type", "error");

			return "admin/error";
		}

		return "redirect:/admin/gameAdmin";
	}

	@PostMapping("/updateGameAsset")
	public String updateGameAdmin(GameAssetEntity item, RedirectAttributes rdra, @RequestParam Long gameId,
			@RequestParam(required = false) MultipartFile image) {

		try {
			GameEntity game = gameService.getGameById(gameId);
			item.setGame(game);
			long limitSize = 5 * 1024 * 1024;
			GameAssetEntity oldItem = gameAssetService.getById(item.getId());
			if (image == null || image.isEmpty()) {
				item.setUrl(oldItem.getUrl());
			} else {
				if (image.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Image must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAsset?id=" + item.getId();
				}

				if (!isAllowedImage(image)) {
					rdra.addFlashAttribute("message", "Image must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAsset?id=" + item.getId();
				}
				String folder = "THUMBNAIL".equals(item.getType()) ? "uploads/thumbnails": "uploads/banners";
				if (oldItem.getUrl() != null && !oldItem.getUrl().equals("noimage.png")) {
					FileUtility.deleteFile(folder, oldItem.getUrl());
				}

				item.setUrl(FileUtility.uploadFileImage(image, folder, limitSize));
			}
			// SAVE
			int result = gameAssetService.update(item);

			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/listGameAsset?gameId=" + item.getGame().getId();
			}
			else if (result == 2) {
				rdra.addFlashAttribute("message", "Sort order already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAsset?id=" + item.getId();
			}

		} catch (Exception e) {
			e.printStackTrace();
			rdra.addFlashAttribute("message", "System error!");
			rdra.addFlashAttribute("type", "error");
			return "redirect:/admin/error";
		}

		return "redirect:/admin/gameAdmin";
	}

}
