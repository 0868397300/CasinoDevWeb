package sopvn.demo.game.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.dto.PageView;
import sopvn.demo.game.pattern.ModelMaker;

@Controller
@RequestMapping("/admin")
public class GameTagController {
	@GetMapping("/gameTag")
	public String Index(Model model, @RequestParam(name = "cp", required = false, defaultValue = "1") int cp) {
		if(cp < 1) cp = 1;
		PageView pv = new PageView();
		pv.setPageCurrent(cp - 1);
		pv.setPageSize(10);
		model.addAttribute("gameTags", ModelMaker.Instance().GetAllPagingGameTag(pv));
		model.addAttribute("pv", pv);
		return "admin/game/gameTag";
	}
}
