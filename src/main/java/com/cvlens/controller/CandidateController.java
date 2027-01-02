package com.cvlens.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.cvlens.service.CandidateService;

/** İlanlar (herkes) ile CV ve başvurular (yalnızca aday; yetki {@code SecurityConfig}'de). */
@Controller
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @GetMapping("/postings")
    public String postings(Model model) {
        model.addAttribute("postings", candidateService.findOpenPostings());
        return "postings";
    }

    @GetMapping("/postings/{id}")
    public String posting(@PathVariable long id, Principal principal, Model model) {
        model.addAttribute("posting", candidateService.findOpenPosting(id));
        model.addAttribute("cvs", candidateService.findCvs(principal.getName()));
        model.addAttribute("applied", candidateService.hasApplied(id, principal.getName()));
        return "posting";
    }

    @PostMapping("/postings/{id}/apply")
    public String apply(@PathVariable long id, @RequestParam long cvId, Principal principal,
                        RedirectAttributes redirect) {
        try {
            int score = candidateService.apply(id, cvId, principal.getName()).getMatchScore();
            redirect.addFlashAttribute("message", "Başvurunuz alındı. Uyum puanınız: %" + score);
            return "redirect:/applications";
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/postings/" + id;
        }
    }

    @GetMapping("/applications")
    public String applications(Principal principal, Model model) {
        model.addAttribute("applications", candidateService.findApplications(principal.getName()));
        return "applications";
    }

    @GetMapping("/cvs")
    public String cvs(Principal principal, Model model) {
        model.addAttribute("cvs", candidateService.findCvs(principal.getName()));
        return "cvs";
    }

    @PostMapping("/cvs")
    public String addCv(@RequestParam String title, @RequestParam String text, Principal principal,
                        RedirectAttributes redirect) {
        try {
            candidateService.addCv(title, text, principal.getName());
            redirect.addFlashAttribute("message", "CV kaydedildi.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addFlashAttribute("title", title);
            redirect.addFlashAttribute("text", text);
        }
        return "redirect:/cvs";
    }

    @PostMapping("/cvs/{id}/delete")
    public String deleteCv(@PathVariable long id, Principal principal, RedirectAttributes redirect) {
        try {
            candidateService.deleteCv(id, principal.getName());
            redirect.addFlashAttribute("message", "CV silindi.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cvs";
    }
}
