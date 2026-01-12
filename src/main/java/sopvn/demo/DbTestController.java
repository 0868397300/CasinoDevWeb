package sopvn.demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class DbTestController {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @GetMapping("/test-db")
    @ResponseBody
    public String testDb() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return "DB CONNECTED OK";
        } catch (Exception e) {
            return "DB ERROR: " + e.getMessage();
        }
    }
}


