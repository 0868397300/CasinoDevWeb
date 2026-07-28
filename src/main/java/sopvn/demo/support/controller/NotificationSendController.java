package sopvn.demo.support.controller;


import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;


import sopvn.demo.support.entity.NotificationEntity;
import sopvn.demo.support.repository.SupportNotificationRepository;



@Controller
@RequestMapping("/admin")
public class NotificationSendController {



private final SupportNotificationRepository repository;



public NotificationSendController(
        SupportNotificationRepository repository){

    this.repository=repository;

}




@GetMapping("/notification/send")
public String sendPage(Model model){


    model.addAttribute(
            "activeModule",
            "SUPPORT");

    model.addAttribute(
            "activeTab",
            "NOTIFICATION");


    return "admin/support/NotificationSend";

}



//
//@PostMapping("/notification/send")
//public String send(
//        @RequestParam String type,
//        @RequestParam String title,
//        @RequestParam String body,
//        @RequestParam(required=false)
//        String payloadJson
//){
//
//
//
//    NotificationEntity entity =
//            new NotificationEntity();
//
//
//    entity.setType(type);
//
//    entity.setTitle(title);
//
//    entity.setBody(body);
//
//    entity.setPayloadJson(payloadJson);
//
//
//
//    repository.save(entity);
//
//
//
//    return "redirect:/admin/notification";
//
//}
@PostMapping("/notification/send")
public String send(
        @RequestParam String type,
        @RequestParam String title,
        @RequestParam String body,
        @RequestParam(required=false) String payloadJson
){

    NotificationEntity entity = new NotificationEntity();

    entity.setType(type);
    entity.setTitle(title);
    entity.setBody(body);
    entity.setPayloadJson(payloadJson);

    entity.setCreatedAt(java.time.LocalDateTime.now());

    repository.save(entity);

    return "redirect:/admin/notification";
}

}