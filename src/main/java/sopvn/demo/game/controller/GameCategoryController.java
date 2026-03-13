package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.service.GameCategoryService;
import sopvn.demo.game.util.FileUtility;

@Controller
@RequestMapping("/admin")
public class GameCategoryController {
	@Autowired
	private GameCategoryService gameCategoryService;
	@Value("${spring.servlet.multipart.max-file-size}")
	private DataSize maxFileSize;
	@GetMapping("/gameCategory")
	public String listGameCategory(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<GameCategoryEntity> pageData = gameCategoryService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			return "admin/game/gameCategory";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Không thể tải danh sách Game Tag");
			return "admin/error";
		}
	}

	@GetMapping("/addGameCategory")
	public String addGameCategory() {
		try {
			return "admin/game/AddGameCategory";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newCategory")
	public String newGameCategory(GameCategoryEntity item, RedirectAttributes rdra,
			@RequestParam("banner") MultipartFile banner, @RequestParam("icon") MultipartFile icon) {

		try {
		     // kiểm tra file rỗng
	        if (banner.isEmpty() || icon.isEmpty()) {
	            rdra.addFlashAttribute("message", "Please select banner and icon image!");
	            rdra.addFlashAttribute("type", "error");
	            return "redirect:/admin/addGameCategory";
	        }

	        // kiểm tra dung lượng file
	        if (banner.getSize() > maxFileSize.toBytes() || icon.getSize() > maxFileSize.toBytes()) {
	            rdra.addFlashAttribute("message", "Image must be smaller than " 
	                    + maxFileSize.toMegabytes() + "MB");
	            rdra.addFlashAttribute("type", "error");
	            return "redirect:/admin/addGameCategory";
	        }
			item.setBannerUrl(FileUtility.uploadFileImage(banner, "uploads/banners"));
			item.setIconUrl(FileUtility.uploadFileImage(icon, "uploads/icons"));

			int result = gameCategoryService.add(item);

			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameCategory";
			} else if (result == 4) {
				rdra.addFlashAttribute("message", "Name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameCategory";
			} else if (result == 5) {
				rdra.addFlashAttribute("message", "DisplayOrder already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameCategory";
			}
		}  catch (Exception e) {
			e.printStackTrace();
		}

		return "redirect:/admin/gameCategory";
	}

	@GetMapping("/deleteGameCategory")
	public String deleteGameTag(@RequestParam("id") Long id, RedirectAttributes rdra) {
		try {
			int result = gameCategoryService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete gameCategory Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameCategory";
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Game Category already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameCategory";
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameCategory";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/gameCategory/{id}")
	public String detailGameCategory(@PathVariable Long id, Model model) {
		try {
			model.addAttribute("gameCategory", gameCategoryService.getGameCategoryById(id));
			return "admin/game/gameCategoryDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
