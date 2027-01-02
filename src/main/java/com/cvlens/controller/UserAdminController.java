package com.cvlens.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.service.AuditService;
import com.cvlens.service.DemoDataService;
import com.cvlens.service.UserService;

/** Yalnızca yöneticiler: kullanıcı listesi, rol atama ve işlem kayıtları (yetki {@code SecurityConfig}'de). */
@Controller
public class UserAdminController {

    private final UserService userService;
    private final AuditService auditService;
    private final DemoDataService demoDataService;

    public UserAdminController(UserService userService, AuditService auditService,
                               DemoDataService demoDataService) {
        this.userService = userService;
        this.auditService = auditService;
        this.demoDataService = demoDataService;
    }

    @GetMapping("/admin/users")
    public String users(Model model) {
        model.addAttribute("users", userService.findAll());
        model.addAttribute("roles", RoleName.values());
        return "users";
    }

    @GetMapping("/admin/logs")
    public String logs(Model model) {
        model.addAttribute("logs", auditService.latest());
        return "logs";
    }

    @PostMapping("/admin/users/{id}/role")
    public String changeRole(@PathVariable long id, @RequestParam RoleName role, Principal principal,
                             RedirectAttributes redirect) {
        try {
            UserAccount user = userService.changeRole(id, role, principal.getName());
            redirect.addFlashAttribute("message", user.getEmail() + " artık " + role.getLabel() + ".");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/demo-data")
    public String loadDemoData(Principal principal, RedirectAttributes redirect) {
        try {
            demoDataService.load(principal.getName());
            redirect.addFlashAttribute("message", "Demo verileri eklendi.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
