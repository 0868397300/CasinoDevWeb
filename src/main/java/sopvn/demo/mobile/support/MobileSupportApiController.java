package sopvn.demo.mobile.support;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.multipart.MultipartFile;

import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.support.service.SupportCenterService;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/support")
public class MobileSupportApiController {

    private final MobileAuthService mobileAuthService;
    private final SupportCenterService supportCenterService;

    public MobileSupportApiController(
            MobileAuthService mobileAuthService,
            SupportCenterService supportCenterService
    ) {
        this.mobileAuthService = mobileAuthService;
        this.supportCenterService = supportCenterService;
    }

    @GetMapping("/faqs")
    public MobileFaqPageResponse faqs(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "") String keyword
    ) {
        mobileAuthService.validateAccessToken(authorization);

        SupportCenterService.FaqPageVm vm = supportCenterService.buildFaqPage(category);

        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        List<MobileFaqResponse> items = vm.items()
                .stream()
                .filter(f -> {
                    if (kw.isBlank()) {
                        return true;
                    }

                    String text = (safe(f.category()) + " " + safe(f.question()) + " " + safe(f.answer()))
                            .toLowerCase(Locale.ROOT);

                    return text.contains(kw);
                })
                .map(f -> new MobileFaqResponse(
                        f.id(),
                        f.category(),
                        f.question(),
                        f.answer(),
                        f.displayOrder()
                ))
                .toList();

        return new MobileFaqPageResponse(
                vm.activeCategory(),
                vm.categoryCounters(),
                items
        );
    }

    @GetMapping("/tickets")
    public MobileTicketListResponse tickets(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        SupportCenterService.TicketListVm vm = supportCenterService.buildTickets(claims.userId());

        List<MobileTicketResponse> tickets = vm.tickets()
                .stream()
                .map(MobileSupportApiController::toTicketResponse)
                .toList();

        return new MobileTicketListResponse(
                vm.totalCount(),
                vm.openCount(),
                vm.processingCount(),
                vm.resolvedCount(),
                tickets
        );
    }

    @GetMapping("/tickets/{ticketId}")
    public MobileTicketDetailResponse ticketDetail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long ticketId
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        SupportCenterService.TicketDetailVm vm =
                supportCenterService.buildTicketDetail(claims.userId(), ticketId);

        List<MobileTicketMessageResponse> messages = vm.messages()
                .stream()
                .map(m -> new MobileTicketMessageResponse(
                        m.id(),
                        m.senderType(),
                        m.admin(),
                        m.message(),
                        m.createdAt() == null ? "" : m.createdAt().toString()
                ))
                .toList();

        List<MobileTicketAttachmentResponse> attachments = vm.attachments()
                .stream()
                .map(a -> new MobileTicketAttachmentResponse(
                        a.id(),
                        a.fileUrl(),
                        a.fileName(),
                        a.createdAt() == null ? "" : a.createdAt().toString()
                ))
                .toList();

        return new MobileTicketDetailResponse(
                toTicketResponse(vm.ticket()),
                messages,
                attachments
        );
    }

    @PostMapping(
            value = "/tickets",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public MobileActionResponse createTicket(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "OTHER") String category,
            @RequestParam String subject,
            @RequestParam String message,
            @RequestParam(required = false) MultipartFile file
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);

        Long ticketId = supportCenterService.createTicket(
                claims.userId(),
                category,
                subject,
                message,
                file
        );

        return new MobileActionResponse(
                true,
                "The support request has been created.",
                ticketId
        );
    }

    @PostMapping(
            value = "/tickets/{ticketId}/messages",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public MobileActionResponse addMessage(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long ticketId,
            @RequestParam(defaultValue = "") String message,
            @RequestParam(required = false) MultipartFile file
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);

        supportCenterService.addUserMessage(
                claims.userId(),
                ticketId,
                message,
                file
        );

        return new MobileActionResponse(
                true,
                "The response has been sent.",
                ticketId
        );
    }

    @PostMapping("/tickets/{ticketId}/delete")
    public MobileActionResponse deleteTicket(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long ticketId
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);

        supportCenterService.deleteTicketConversation(
                claims.userId(),
                ticketId
        );

        return new MobileActionResponse(
                true,
                "The conversation has been deleted.",
                ticketId
        );
    }

    private static MobileTicketResponse toTicketResponse(SupportCenterService.TicketVm t) {
        return new MobileTicketResponse(
                t.id(),
                t.category(),
                t.subject(),
                t.status(),
                t.statusLabel(),
                t.priority(),
                t.createdAt() == null ? "" : t.createdAt().toString(),
                t.closedAt() == null ? "" : t.closedAt().toString(),
                t.messageCount()
        );
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    @ExceptionHandler(MobileAuthException.class)
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, Object> handleMobileAuth(MobileAuthException ex) {
        return Map.of(
                "success", false,
                "message", ex.getMessage()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> handleBadRequest(IllegalArgumentException ex) {
        return Map.of(
                "success", false,
                "message", ex.getMessage()
        );
    }

    @ExceptionHandler(Exception.class)
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, Object> handleServerError(Exception ex) {
        return Map.of(
                "success", false,
                "message", "Unable to process the support request: " + ex.getMessage()
        );
    }

    public record MobileFaqPageResponse(
            String activeCategory,
            Map<String, Long> categoryCounters,
            List<MobileFaqResponse> items
    ) {
    }

    public record MobileFaqResponse(
            Long id,
            String category,
            String question,
            String answer,
            Integer displayOrder
    ) {
    }

    public record MobileTicketListResponse(
            long totalCount,
            long openCount,
            long processingCount,
            long resolvedCount,
            List<MobileTicketResponse> tickets
    ) {
    }

    public record MobileTicketResponse(
            Long id,
            String category,
            String subject,
            String status,
            String statusLabel,
            String priority,
            String createdAt,
            String closedAt,
            long messageCount
    ) {
    }

    public record MobileTicketDetailResponse(
            MobileTicketResponse ticket,
            List<MobileTicketMessageResponse> messages,
            List<MobileTicketAttachmentResponse> attachments
    ) {
    }

    public record MobileTicketMessageResponse(
            Long id,
            String senderType,
            boolean admin,
            String message,
            String createdAt
    ) {
    }

    public record MobileTicketAttachmentResponse(
            Long id,
            String fileUrl,
            String fileName,
            String createdAt
    ) {
    }

    public record MobileActionResponse(
            boolean success,
            String message,
            Long ticketId
    ) {
    }
}