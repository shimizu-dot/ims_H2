package com.example.IMS.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.IMS.service.ForecastService;

@Controller
public class ForecastController {

    private final ForecastService forecastService;

    public ForecastController(ForecastService forecastService) {
        this.forecastService = forecastService;
    }

    @GetMapping("/forecast")
    public String list(Model model) {
        model.addAttribute("forecasts", forecastService.forecastRows());
        return "forecast/list";
    }
}
