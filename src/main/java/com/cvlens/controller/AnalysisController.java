package com.cvlens.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.service.ScoringService;

import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AnalysisController {

    static final String VIEW = "index";

    private final ScoringService scoringService;

    public AnalysisController(ScoringService scoringService) {
        this.scoringService = scoringService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("history", scoringService.findHistory());
        return VIEW;
    }

    @PostMapping("/analyze")
    public String analyze(@RequestParam(required = false) String cvText,
                          @RequestParam(required = false) String jobDescriptionText,
                          Model model,
                          HttpServletResponse response) {
        model.addAttribute("cvText", cvText);
        model.addAttribute("jobDescriptionText", jobDescriptionText);
        try {
            AnalysisRecord result = scoringService.analyzeAndSave(cvText, jobDescriptionText);
            model.addAttribute("result", result);
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("history", scoringService.findHistory());
        return VIEW;
    }
}
