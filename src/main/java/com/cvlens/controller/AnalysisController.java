package com.cvlens.controller;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.service.PdfTextExtractor;
import com.cvlens.service.ScoringService;

import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AnalysisController {

    static final String VIEW = "index";

    private final ScoringService scoringService;
    private final PdfTextExtractor pdfTextExtractor;

    public AnalysisController(ScoringService scoringService, PdfTextExtractor pdfTextExtractor) {
        this.scoringService = scoringService;
        this.pdfTextExtractor = pdfTextExtractor;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("history", scoringService.findHistory());
        return VIEW;
    }

    /**
     * CV, yüklenen PDF'ten ya da yapıştırılan metinden alınır; PDF seçildiyse PDF kullanılır.
     * PDF okunamazsa yapıştırılan metne sessizce geçilmez, hata gösterilir.
     */
    @PostMapping("/analyze")
    public String analyze(@RequestParam(required = false) String cvText,
                          @RequestParam(required = false) String jobDescriptionText,
                          @RequestParam(required = false) MultipartFile cvFile,
                          Model model,
                          HttpServletResponse response) {
        model.addAttribute("cvText", cvText);
        model.addAttribute("jobDescriptionText", jobDescriptionText);
        try {
            String effectiveCvText = cvText;
            if (cvFile != null && !cvFile.isEmpty()) {
                effectiveCvText = pdfTextExtractor.extractText(readBytes(cvFile));
                model.addAttribute("cvText", effectiveCvText);
                model.addAttribute("cvFileName", cvFile.getOriginalFilename());
            }
            AnalysisRecord result = scoringService.analyzeAndSave(effectiveCvText, jobDescriptionText);
            model.addAttribute("result", result);
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("history", scoringService.findHistory());
        return VIEW;
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Yüklenen dosya okunamadı.", e);
        }
    }
}
