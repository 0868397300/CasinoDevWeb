package sopvn.demo.mobile.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sopvn.demo.core.dto.HomePageVm;
import sopvn.demo.core.service.HomeService;

/**
 * Public read-only API used by the Flutter client shell.
 *
 * Data is loaded through the same HomeService used by the Thymeleaf website:
 * - Core DB: categories, providers, games, promotions and jackpot pools.
 * - History DB: today's KPI and hot games calculated from rounds/bets.
 */
@RestController
@RequestMapping("/api/mobile")
public class MobileHomeApiController {

    private final HomeService homeService;

    public MobileHomeApiController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping("/home")
    public MobileHomeResponse home() {
        return new MobileHomeResponse(
                new MobileBrand(
                        "GamingHub",
                        "G",
                        "Trải nghiệm giải trí trực tuyến"
                ),
                OffsetDateTime.now(ZoneOffset.UTC),
                homeService.buildHomeVm()
        );
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "CasinoSimPlatform Mobile API",
                "time", OffsetDateTime.now(ZoneOffset.UTC)
        );
    }

    public record MobileBrand(
            String name,
            String mark,
            String tagline
    ) {}

    public record MobileHomeResponse(
            MobileBrand brand,
            OffsetDateTime generatedAt,
            HomePageVm data
    ) {}
}
