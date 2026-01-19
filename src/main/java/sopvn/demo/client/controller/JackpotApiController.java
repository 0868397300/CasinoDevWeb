package sopvn.demo.client.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.core.repository.HomeRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class JackpotApiController {

    private final HomeRepository repo;

    public JackpotApiController(HomeRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/jackpots")
    public Map<String, Object> jackpots() {
        var res = new HashMap<String, Object>();

        List<?> jackpots = repo.findJackpotsTop(12); // bạn đổi số lượng tùy UI
        res.put("jackpots", jackpots);

        long total = 0L;
        if (jackpots != null) {
            for (Object o : jackpots) {
                // JackpotDto của bạn thường có getPoolBalance() hoặc getCurrentAmount()
                // Mình xử lý theo reflection để không phụ thuộc class name của bạn
                try {
                    var m = o.getClass().getMethod("getPoolBalance");
                    Object v = m.invoke(o);
                    if (v instanceof Number n) total += n.longValue();
                } catch (Exception ignored) {
                    try {
                        var m2 = o.getClass().getMethod("getCurrentAmount");
                        Object v2 = m2.invoke(o);
                        if (v2 instanceof Number n2) total += n2.longValue();
                    } catch (Exception ignored2) { }
                }
            }
        }
        res.put("total", total);

        return res;
    }
}
