package dev.importflow.auth;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import java.security.Principal;

@ControllerAdvice
public class ViewerModel {
    @ModelAttribute("viewerUsername")
    String username(Principal principal) { return principal == null ? "" : principal.getName(); }
}
