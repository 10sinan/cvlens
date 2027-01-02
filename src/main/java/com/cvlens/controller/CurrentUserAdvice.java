package com.cvlens.controller;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.cvlens.model.RoleName;

import jakarta.servlet.http.HttpServletRequest;

/** Üst menünün kullandığı bilgiler: giriş yapan kullanıcı ve yönetici olup olmadığı. */
@ControllerAdvice
public class CurrentUserAdvice {

    @ModelAttribute
    public void addCurrentUser(Model model, HttpServletRequest request) {
        model.addAttribute("currentUser", request.getRemoteUser());
        model.addAttribute("isAdmin", request.isUserInRole(RoleName.ADMIN.name()));
    }
}
