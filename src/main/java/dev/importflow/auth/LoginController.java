package dev.importflow.auth;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
public class LoginController {
    @GetMapping("/login") String login() { return "login"; }
    @GetMapping("/") String home() { return "redirect:/imports"; }
}
