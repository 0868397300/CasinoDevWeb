package sopvn.demo;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Controller
public class DbTestController {

    @PersistenceContext
    private EntityManager em;

    @GetMapping("/test-db")
    @ResponseBody
    public String testDb() {
        try {
            em.createNativeQuery("SELECT 1").getSingleResult();
            return "DB CONNECTED OK";
        } catch (Exception e) {
            return "DB ERROR: " + e.getMessage();
        }
    }
}


