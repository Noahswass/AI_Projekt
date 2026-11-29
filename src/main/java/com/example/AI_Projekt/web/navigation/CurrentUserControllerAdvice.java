package com.example.AI_Projekt.web.navigation;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

@ControllerAdvice
public class CurrentUserControllerAdvice {
    @ModelAttribute ("username")
    public String username(Principal principal) {
        return principal == null ? null : principal.getName();
    }
}
