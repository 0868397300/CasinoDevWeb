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

import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.service.GameProviderService;
import sopvn.demo.game.util.FileUtility;

@Controller
@RequestMapping("/admin")
public class GameProviderController {
	@Autowired
	private GameProviderService gameProviderService;
	@GetMapping("/gameProvider")
	public String listGameProvider(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			Model model) {
		try {
			Page<GameProviderEntity> pageData = gameProviderService.getPaging(page, size);
			model.addAttribute("list",pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_PROVIDER");
			return "admin/game/gameProvider";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
	@GetMapping("/addGameProvider")
	public String addGameProvider() {
		try {
			return "admin/game/AddGameProvider";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newProvider")
	public String newGameProvider(GameProviderEntity item, RedirectAttributes rdra,
			@RequestParam("banner") MultipartFile banner, @RequestParam("logo") MultipartFile logo,
			@RequestParam(value = "active", defaultValue = "0") int active) {

		try {

			item.setIsActive(active == 1);

			long limitSize = 5 * 1024 * 1024;

			// Banner
			if (banner.isEmpty()) {
				item.setBannerUrl("noimage.png");
			} else {

				if (banner.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Banner must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameProvider";
				}

				String bannerType = banner.getContentType();

				if (!bannerType.equals("image/png") && !bannerType.equals("image/jpeg")) {
					rdra.addFlashAttribute("message", "Banner must be PNG or JPG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameProvider";
				}

				item.setBannerUrl(FileUtility.uploadFileImage(banner, "uploads/banners", limitSize));
			}

			// Logo
			if (logo.isEmpty()) {
				item.setLogoUrl("noimage.png");
			} else {

				if (logo.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Logo must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameProvider";
				}

				String logoType = logo.getContentType();

				if (!logoType.equals("image/png") && !logoType.equals("image/jpeg")) {
					rdra.addFlashAttribute("message", "Icon must be PNG or JPG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/addGameProvider";
				}

				item.setLogoUrl(FileUtility.uploadFileImage(logo, "uploads/logos", limitSize));
			}

			int result = gameProviderService.add(item);

			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameProvider";
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameProvider";
			} 
		} catch (Exception e) {
			e.printStackTrace();
		}

		return "redirect:/admin/gameProvider";
	}

	@GetMapping("/deleteGameProvider")
	public String deleteGameProvider(@RequestParam("id") Long id, RedirectAttributes rdra) {
		try {
			int result = gameProviderService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete gameProvider Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameProvider";
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Game provider already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameProvider";
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameProvider";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/gameProvider/{id}")
	public String detailGameProvider(@PathVariable Long id, Model model) {
		try {
			model.addAttribute("gameProvider", gameProviderService.getGameProviderById(id));
			return "admin/game/gameProviderDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/updateProvider")
	public String updateGameProvider(GameProviderEntity item, RedirectAttributes rdra,
			@RequestParam("banner") MultipartFile banner, @RequestParam("logo") MultipartFile logo) {

		try {
			long limitSize = 5 * 1024 * 1024;
			GameProviderEntity oldItem = gameProviderService.getGameProviderById(item.getId());

			// Banner
			if (banner.isEmpty()) {
				item.setBannerUrl(oldItem.getBannerUrl());
			} else {

				if (banner.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Banner must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameProvider/" + item.getId();
				}

				String bannerType = banner.getContentType();

				if (!bannerType.equals("image/png") && !bannerType.equals("image/jpeg")) {
					rdra.addFlashAttribute("message", "Banner must be PNG or JPG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameProvider/" + item.getId();
				}

				if (!oldItem.getBannerUrl().equals("noimage.png")) {
					FileUtility.deleteFile("uploads/banners", oldItem.getBannerUrl());
				}

				item.setBannerUrl(FileUtility.uploadFileImage(banner, "uploads/banners", limitSize));
			}
			// Logo
			if (logo.isEmpty()) {
				item.setLogoUrl(oldItem.getLogoUrl());
			} else {

				if (logo.getSize() > limitSize) {
					rdra.addFlashAttribute("message", "Icon must be smaller than 5MB");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameProvider/" + item.getId();
				}

				String logoType = logo.getContentType();

				if (!logoType.equals("image/png") && !logoType.equals("image/jpeg")) {
					rdra.addFlashAttribute("message", "Icon must be PNG or JPG!");
					rdra.addFlashAttribute("type", "error");
					return "redirect:/admin/gameProvider/" + item.getId();
				}

				if (!oldItem.getLogoUrl().equals("noimage.png")) {
					FileUtility.deleteFile("uploads/logos", oldItem.getLogoUrl());
				}

				item.setLogoUrl(FileUtility.uploadFileImage(logo, "uploads/logos", limitSize));
			}

			int result = gameProviderService.update(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game logo success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameProvider";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameProvider/" + item.getId();
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameProvider/" + item.getId();
			}
		} catch (Exception e) {
			e.printStackTrace();
			return "redirect:/admin/gameProvider/" + item.getId();
		}

		return "redirect:/admin/gameProvider";
	}
}
