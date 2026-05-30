package com.myemail.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping({"/", "/login"})
    public String login() {
        return "login";
    }

    @GetMapping("/admin/**")
    public String adminPages() {
        return "admin/index";
    }

    @GetMapping("/user/**")
    public String userPages() {
        return "user/index";
    }
}
