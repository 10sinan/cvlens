package com.cvlens.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.cvlens.model.ApplicationStatus;
import com.cvlens.service.HiringService;

/** Yalnızca İK: şirket, ilanlar ve gelen başvurular (yetki {@code SecurityConfig}'de). */
@Controller
@RequestMapping("/hr")
public class HrController {

    private final HiringService hiringService;

    public HrController(HiringService hiringService) {
        this.hiringService = hiringService;
    }

    @GetMapping
    public String home(Principal principal, Model model) {
        model.addAttribute("company", hiringService.findCompany(principal.getName()).orElse(null));
        model.addAttribute("postings", hiringService.findPostings(principal.getName()));
        return "hr";
    }

    @PostMapping("/company")
    public String createCompany(@RequestParam String name, Principal principal, RedirectAttributes redirect) {
        return run(redirect, "Şirket eklendi.", "/hr", () -> hiringService.createCompany(name, principal.getName()));
    }

    @PostMapping("/postings")
    public String publish(@RequestParam String title, @RequestParam String description, Principal principal,
                          RedirectAttributes redirect) {
        try {
            hiringService.publish(title, description, principal.getName());
            redirect.addFlashAttribute("message", "İlan yayımlandı.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addFlashAttribute("title", title);
            redirect.addFlashAttribute("description", description);
        }
        return "redirect:/hr";
    }

    @GetMapping("/postings/{id}")
    public String posting(@PathVariable long id, Principal principal, Model model) {
        model.addAttribute("posting", hiringService.findPosting(id, principal.getName()));
        model.addAttribute("applications", hiringService.findApplications(id, principal.getName()));
        model.addAttribute("statuses", ApplicationStatus.values());
        return "hr-posting";
    }

    @PostMapping("/postings/{id}/close")
    public String close(@PathVariable long id, Principal principal, RedirectAttributes redirect) {
        return run(redirect, "İlan kapatıldı.", "/hr", () -> hiringService.close(id, principal.getName()));
    }

    @PostMapping("/postings/{id}/applications/{applicationId}/status")
    public String changeStatus(@PathVariable long id, @PathVariable long applicationId,
                               @RequestParam ApplicationStatus status, Principal principal,
                               RedirectAttributes redirect) {
        return run(redirect, "Başvuru durumu değiştirildi.", "/hr/postings/" + id,
                () -> hiringService.changeStatus(applicationId, status, principal.getName()));
    }

    @PostMapping("/postings/{id}/applications/{applicationId}/notes")
    public String addNote(@PathVariable long id, @PathVariable long applicationId, @RequestParam String text,
                          Principal principal, RedirectAttributes redirect) {
        return run(redirect, "Not eklendi.", "/hr/postings/" + id,
                () -> hiringService.addNote(applicationId, text, principal.getName()));
    }

    private static String run(RedirectAttributes redirect, String success, String target, Runnable action) {
        try {
            action.run();
            redirect.addFlashAttribute("message", success);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + target;
    }
}
