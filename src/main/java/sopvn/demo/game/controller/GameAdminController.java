package sopvn.demo.game.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.service.GameCategoryService;
import sopvn.demo.game.service.GameProviderService;
import sopvn.demo.game.service.GameService;
import sopvn.demo.game.service.GameTypeService;
import sopvn.demo.game.service.GameTagService;
import sopvn.demo.game.util.FileUtility;

@Controller
@RequestMapping("/admin")
public class GameAdminController {
	@Autowired
	private GameService gameService;
	@Autowired
	private GameCategoryService gameCategoryService;
	@Autowired
	private GameProviderService gameProviderService;
	@Autowired
	private GameTypeService gameTypeService;
	@Autowired
	private GameTagService gameTagService;

	@GetMapping("/gameAdmin")
	public String listGame(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
			@RequestParam(required = false) Long tagId, Model model) {
		try {
			Page<GameEntity> pageData = tagId != null && tagId > 0
					? gameService.getPagingByTag(tagId, page, size)
					: gameService.getPaging(page, size);
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_GAME");
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("pageSize", size);
			model.addAttribute("selectedTagId", tagId);
			model.addAttribute("gameTags", gameTagService.getActiveTag(1));
			return "admin/game/game";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Unable to load the game list.");
			return "admin/error";
		}
	}

	@GetMapping("/listGameByProviderId")
	public String listGameByProviderId(@RequestParam("providerId") long providerId, @RequestParam("cateId") long cateId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<GameEntity> pageData = gameService.getPagingByProviderId(providerId, page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("cateId", cateId);
			model.addAttribute("providerId", providerId);
			return "admin/game/listGame";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/listGameByCategoryId")
	public String listGameByCategoryId(@RequestParam("cateId") long cateId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<GameEntity> pageData = gameService.getPagingByCategoryId(cateId, page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("cateId", cateId);
			return "admin/game/listGameByCateId";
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

	@GetMapping("/addGameAdmin")
	public String addGameA(Model model, @RequestParam(required = false) Long cateId,
			@RequestParam(required = false) Long providerId, @RequestParam String source) {
		try {
			List<GameCategoryEntity> listCate = gameCategoryService.getActiveCate(true);
			List<GameTypeEntity> listGameType = gameTypeService.getActiveGameType(true);
			model.addAttribute("categories", listCate);
			model.addAttribute("types", listGameType);
			model.addAttribute("cateId", cateId);
			model.addAttribute("providerId", providerId);
			if (cateId != null) {
				model.addAttribute("category", gameCategoryService.getGameCategoryById(cateId));
				List<GameProviderEntity> providers = gameProviderService.getAllByCateId(cateId);

				model.addAttribute("providers", providers);
			}

			if (providerId != null) {
				model.addAttribute("provider", gameProviderService.getGameProviderById(providerId));
			}
			model.addAttribute("source", source);
			return "admin/game/AddGameAdmin";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newGame")
	public String newGameAdmin(GameEntity item, RedirectAttributes rdra,
			@RequestParam(required = false) MultipartFile banner,
			@RequestParam(required = false) MultipartFile thumbnail, @RequestParam(required = false) Long categoryId,
			@RequestParam(required = false) Long gameProviderId, @RequestParam(required = false) Long gameTypeId,
			@RequestParam(required = false) Integer active, @RequestParam(required = false) Integer hasDemo,
			@RequestParam String source) {
		try {
			item.setStatus(active != null && active == 1 ? "ACTIVE" : "COMINGSOON");
			item.setHasDemo(hasDemo != null && hasDemo == 1);
			if (categoryId == null || gameProviderId == null || gameTypeId == null) {
				rdra.addFlashAttribute("message", "Please select Category, Provider, Type!");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAdmin";
			}

			item.setCategory(gameCategoryService.getGameCategoryById(categoryId));
			item.setProvider(gameProviderService.getGameProviderById(gameProviderId));
			item.setGameType(gameTypeService.getGameTypeById(gameTypeId));
			if (item.getMinBet() == null || item.getMaxBet() == null) {
				rdra.addFlashAttribute("message", "Min bet and Max bet cannot be null!");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
						+ item.getProvider().getId() + "&source=" + source;
			}

			if (item.getMaxBet() <= item.getMinBet()) {
				rdra.addFlashAttribute("message", "Max bet must be higher than min bet !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
						+ item.getProvider().getId() + "&source=" + source;
			}
			long limitSize = 5 * 1024 * 1024;

			// Banner
			if (banner == null || banner.isEmpty()) {
				item.setBannerUrl("noimage.png");
			} else {

				if (banner.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Banner must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
							+ item.getProvider().getId() + "&source=" + source;
				}

				if (!isAllowedImage(banner)) {
					rdra.addFlashAttribute("message", "Banner must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
							+ item.getProvider().getId() + "&source=" + source;
				}

				item.setBannerUrl(FileUtility.uploadFileImage(banner, "uploads/banners", limitSize));
			}

			// Thumbnail
			if (thumbnail == null || thumbnail.isEmpty()) {
				item.setThumbnailUrl("noimage.png");
			} else {

				if (thumbnail.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Thumbnail must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
							+ item.getProvider().getId() + "&source=" + source;
				}
				if (!isAllowedImage(thumbnail)) {
					rdra.addFlashAttribute("message", "Thumbnail must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
							+ item.getProvider().getId() + "&source=" + source;
				}
				item.setThumbnailUrl(FileUtility.uploadFileImage(thumbnail, "uploads/thumbnails", limitSize));
			}

			int result = gameService.addGame(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add game success !");
				rdra.addFlashAttribute("type", "success");
				if ("provider".equals(source)) {
					return "redirect:/admin/listGameByProviderId?providerId=" + item.getProvider().getId() + "&cateId="
							+ item.getCategory().getId();
				} else if ("category".equals(source)) {
					return "redirect:/admin/listGameByCategoryId?cateId=" + item.getCategory().getId();
				}
				return "redirect:/admin/gameAdmin";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
						+ item.getProvider().getId() + "&source=" + source;
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameAdmin?cateId=" + item.getCategory().getId() + "&providerId="
						+ item.getProvider().getId() + "&source=" + source;
			}

		} catch (Exception e) {
			e.printStackTrace();
			rdra.addFlashAttribute("message", "Upload failed! Check file or data.");
			rdra.addFlashAttribute("type", "error");

			return "admin/error";
		}

		return "redirect:/admin/gameAdmin";
	}

	@GetMapping("/deleteGameAdmin")
	public String deleteGameAdmin(@RequestParam("id") Long id, @RequestParam String source, RedirectAttributes rdra) {
		try {
			GameEntity game = gameService.getGameById(id);
			Long providerId = game.getProvider().getId();
			Long categoryId = game.getCategory().getId();
			int result = gameService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete game Success !");
				rdra.addFlashAttribute("type", "success");
				if ("provider".equals(source)) {
					return "redirect:/admin/listGameByProviderId?providerId=" + providerId + "&cateId=" + categoryId;
				} else if ("category".equals(source)) {
					return "redirect:/admin/listGameByCategoryId?cateId=" + categoryId;
				}
				return "redirect:/admin/gameAdmin";
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Game already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin";
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/gameAdmin/{id}")
	public String detailGameAdmin(@PathVariable Long id, @RequestParam String source, Model model) {

		try {
			GameEntity game = gameService.getGameById(id);
			model.addAttribute("categories", gameCategoryService.getActiveCate(true));
			model.addAttribute("providers", gameProviderService.getAllByCateId(game.getCategory().getId()));
			model.addAttribute("types", gameTypeService.getActiveGameType(true));
			model.addAttribute("gameAdmin", game);
			model.addAttribute("source", source);
			return "admin/game/gameAdminDetail";

		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@PostMapping("/updateGameAdmin")
	public String updateGameAdmin(GameEntity item, RedirectAttributes rdra,
			@RequestParam(required = false) MultipartFile banner,
			@RequestParam(required = false) MultipartFile thumbnail, @RequestParam(required = false) Long categoryId,
			@RequestParam(required = false) Long gameProviderId, @RequestParam(required = false) Long gameTypeId,
			@RequestParam(required = false) Integer active, @RequestParam(required = false) Boolean hasDemo,
			@RequestParam String source) {

		try {
			item.setStatus(active != null && active == 1 ? "ACTIVE" : "COMINGSOON");
			item.setHasDemo(hasDemo != null && hasDemo);
			if (categoryId == null || gameProviderId == null || gameTypeId == null) {
				rdra.addFlashAttribute("message", "Please select Category, Provider, Type!");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
			}

			item.setCategory(gameCategoryService.getGameCategoryById(categoryId));
			item.setProvider(gameProviderService.getGameProviderById(gameProviderId));
			item.setGameType(gameTypeService.getGameTypeById(gameTypeId));
			if (item.getMinBet() == null || item.getMaxBet() == null) {
				rdra.addFlashAttribute("message", "Min bet and Max bet cannot be null!");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
			}

			if (item.getMaxBet() <= item.getMinBet()) {
				rdra.addFlashAttribute("message", "Max bet must be higher than min bet !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
			}
			long limitSize = 5 * 1024 * 1024;
			GameEntity oldItem = gameService.getGameById(item.getId());
			// BANNER
			if (banner == null || banner.isEmpty()) {
				item.setBannerUrl(oldItem.getBannerUrl());
			} else {
				if (banner.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Banner must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
				}

				if (!isAllowedImage(banner)) {
					rdra.addFlashAttribute("message", "Banner must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
				}

				if (oldItem.getBannerUrl() != null && !oldItem.getBannerUrl().equals("noimage.png")) {
					FileUtility.deleteFile("uploads/banners", oldItem.getBannerUrl());
				}

				item.setBannerUrl(FileUtility.uploadFileImage(banner, "uploads/banners", limitSize));
			}

			// THUMBNAIL
			if (thumbnail == null || thumbnail.isEmpty()) {
				item.setThumbnailUrl(oldItem.getThumbnailUrl());
			} else {
				if (thumbnail.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Thumbnail must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
				}

				if (!isAllowedImage(thumbnail)) {
					rdra.addFlashAttribute("message", "Thumbnail must be PNG, JPG, WEBP, GIF or SVG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
				}

				if (oldItem.getThumbnailUrl() != null && !oldItem.getThumbnailUrl().equals("noimage.png")) {
					FileUtility.deleteFile("uploads/thumbnails", oldItem.getThumbnailUrl());
				}

				item.setThumbnailUrl(FileUtility.uploadFileImage(thumbnail, "uploads/thumbnails", limitSize));
			}
			if ("ACTIVE".equals(item.getStatus())) {
				boolean valid = gameService.checkGameExistInGameRule(item.getId());
				if (!valid) {
					rdra.addFlashAttribute("message", "Game must have at least one rule before ACTIVE!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
				}
			}
			// SAVE
			int result = gameService.update(item);

			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game success !");
				rdra.addFlashAttribute("type", "success");
				if ("provider".equals(source)) {
					return "redirect:/admin/listGameByProviderId?providerId=" + item.getProvider().getId() + "&cateId="
							+ item.getCategory().getId();
				} else if ("category".equals(source)) {
					return "redirect:/admin/listGameByCategoryId?cateId=" + item.getCategory().getId();
				}
				return "redirect:/admin/gameAdmin";
			}

			else if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
			}

			else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameAdmin/" + item.getId() + "?source=" + source;
			}

		} catch (Exception e) {
			e.printStackTrace();
			rdra.addFlashAttribute("message", "System error!");
			rdra.addFlashAttribute("type", "error");
			return "redirect:/admin/gameAdmin/";
		}

		return "redirect:/admin/gameAdmin";
	}

	@GetMapping("/getProviderByCateId")
	@ResponseBody
	public Object getProviderByCateId(@RequestParam Long cateId) {
		List<GameProviderEntity> list = gameProviderService.getAllByCateId(cateId);
		return list;
	}
}