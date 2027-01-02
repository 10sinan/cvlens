package com.cvlens.controller;

import java.io.IOException;
import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.cvlens.service.AnalysisOutcome;
import com.cvlens.service.AnalysisService;
import com.cvlens.service.JobPostingFetcher;
import com.cvlens.service.PdfTextExtractor;
import com.cvlens.service.ScoringService;

import jakarta.servlet.http.HttpServletResponse;

@Controller
public class AnalysisController {

    static final String VIEW = "index";

    private final AnalysisService analysisService;
    private final ScoringService scoringService;
    private final PdfTextExtractor pdfTextExtractor;
    private final JobPostingFetcher jobPostingFetcher;

    public AnalysisController(AnalysisService analysisService, ScoringService scoringService,
                              PdfTextExtractor pdfTextExtractor, JobPostingFetcher jobPostingFetcher) {
        this.analysisService = analysisService;
        this.scoringService = scoringService;
        this.pdfTextExtractor = pdfTextExtractor;
        this.jobPostingFetcher = jobPostingFetcher;
    }

    @GetMapping("/")
    public String home(Model model, Principal principal) {
        model.addAttribute("history", scoringService.findHistory(principal.getName()));
        return VIEW;
    }

    /**
     * CV, yüklenen PDF'ten ya da yapıştırılan metinden alınır; PDF seçildiyse PDF kullanılır.
     * İlan da aynı şekilde linkten ya da yapıştırılan metinden alınır; link girildiyse link kullanılır.
     * PDF okunamazsa veya link çekilemezse yapıştırılan metne sessizce geçilmez, hata gösterilir.
     *
     * <p>Link denendikten sonra (başarılı ya da değil) link alanı boşaltılır: aksi halde kullanıcının
     * kutuda düzelttiği veya yapıştırdığı metin bir sonraki gönderimde yine link tarafından ezilirdi.
     *
     * <p>{@code useAi} yalnızca kullanıcı kutuyu işaretlediyse gelir; metinler onaysız Gemini'ye gönderilmez.
     */
    @PostMapping("/analyze")
    public String analyze(@RequestParam(required = false) String cvText,
                          @RequestParam(required = false) String jobDescriptionText,
                          @RequestParam(required = false) MultipartFile cvFile,
                          @RequestParam(required = false) String jobUrl,
                          @RequestParam(defaultValue = "false") boolean useAi,
                          Model model,
                          Principal principal,
                          HttpServletResponse response) {
        model.addAttribute("cvText", cvText);
        model.addAttribute("jobDescriptionText", jobDescriptionText);
        model.addAttribute("jobUrl", jobUrl);
        model.addAttribute("useAi", useAi);
        try {
            String effectiveCvText = cvText;
            if (cvFile != null && !cvFile.isEmpty()) {
                effectiveCvText = pdfTextExtractor.extractText(readBytes(cvFile));
                model.addAttribute("cvText", effectiveCvText);
                model.addAttribute("cvFileName", cvFile.getOriginalFilename());
            }
            String effectiveJobText = jobDescriptionText;
            if (jobUrl != null && !jobUrl.isBlank()) {
                model.addAttribute("jobUrl", "");
                effectiveJobText = jobPostingFetcher.fetchText(jobUrl);
                model.addAttribute("jobDescriptionText", effectiveJobText);
                model.addAttribute("jobSourceUrl", jobUrl.strip());
            }
            AnalysisOutcome outcome = analysisService.analyze(effectiveCvText, effectiveJobText, useAi);
            model.addAttribute("result", outcome.record());
            model.addAttribute("aiNotice", outcome.aiNotice());
            model.addAttribute("generalWords", outcome.generalWords());
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute("error", e.getMessage());
        }
        model.addAttribute("history", scoringService.findHistory(principal.getName()));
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
