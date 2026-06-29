package com.example.IMS.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ManualController {

    @GetMapping("/manual/admin")
    public String adminManual() {
        return "redirect:/docs/manual-admin.html";
    }

    @GetMapping("/manual/operator")
    public String operatorManual() {
        return "redirect:/docs/manual-operator.html";
    }
}
