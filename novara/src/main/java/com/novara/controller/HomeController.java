package com.novara.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Model model, Principal principal) {
        model.addAttribute("title", "Novara");
        model.addAttribute("message", "Explore. Learn. Play.");
        if (principal != null) {
            model.addAttribute("accountEmail", principal.getName());
        }

        return "index";
    }
}
