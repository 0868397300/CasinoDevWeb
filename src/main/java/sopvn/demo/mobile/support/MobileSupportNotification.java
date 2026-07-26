package sopvn.demo.mobile.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sopvn.demo.support.entity.NotificationEntity;
import sopvn.demo.support.service.SupportNotificationService;

@RestController
@RequestMapping("/api/mobile/support/notifications")
public class MobileSupportNotification {

    @Autowired
    private SupportNotificationService supportNotificationService;

    @GetMapping
    public ResponseEntity<Page<NotificationEntity>> getNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<NotificationEntity> result =
                supportNotificationService.getPaging(page, size);

        return ResponseEntity.ok(result);
    }
}