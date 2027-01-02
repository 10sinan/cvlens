package com.cvlens.controller;

import java.util.Map;
import java.util.Objects;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.cvlens.model.RoleName;

import jakarta.servlet.http.HttpServletRequest;

/** Üst menünün kullandığı bilgiler: giriş yapan kullanıcı ve rolü. */
@ControllerAdvice
public class CurrentUserAdvice {

    @ModelAttribute
    public void addCurrentUser(Model model, HttpServletRequest request) {
        model.addAllAttributes(attributes(request));
    }

    static Map<String, Object> attributes(HttpServletRequest request) {
        return Map.of(
                "currentUser", Objects.requireNonNullElse(request.getRemoteUser(), ""),
                "isCandidate", request.isUserInRole(RoleName.ADAY.name()),
                "isHr", request.isUserInRole(RoleName.IK.name()),
                "isAdmin", request.isUserInRole(RoleName.ADMIN.name()));
    }
}
