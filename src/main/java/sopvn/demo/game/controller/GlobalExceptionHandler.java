package sopvn.demo.game.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public void handle(Exception e){
        System.out.println("===== GLOBAL ERROR =====");
        e.printStackTrace();
    }
}
