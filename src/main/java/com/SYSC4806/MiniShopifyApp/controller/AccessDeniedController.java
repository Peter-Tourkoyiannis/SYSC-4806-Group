package com.SYSC4806.MiniShopifyApp.controller;

import com.SYSC4806.MiniShopifyApp.security.AppAccessDeniedHandler;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AccessDeniedController {

    @GetMapping("/access-denied")
    public String accessDenied(HttpSession session, Model model) {
        model.addAttribute("currentRole", session.getAttribute(AppAccessDeniedHandler.CURRENT_ROLE) != null
                ? session.getAttribute(AppAccessDeniedHandler.CURRENT_ROLE) : "Guest");
        model.addAttribute("requiredRole", session.getAttribute(AppAccessDeniedHandler.REQUIRED_ROLE) != null
                ? session.getAttribute(AppAccessDeniedHandler.REQUIRED_ROLE) : "the required role");
        model.addAttribute("accessDeniedMessage", session.getAttribute(AppAccessDeniedHandler.MESSAGE));
        model.addAttribute("retryPath", safeRetryPath(
                session.getAttribute(AppAccessDeniedHandler.RETRY_PATH)));

        session.removeAttribute(AppAccessDeniedHandler.CURRENT_ROLE);
        session.removeAttribute(AppAccessDeniedHandler.REQUIRED_ROLE);
        session.removeAttribute(AppAccessDeniedHandler.MESSAGE);
        session.removeAttribute(AppAccessDeniedHandler.RETRY_PATH);
        return "access-denied";
    }

    private String safeRetryPath(Object candidate) {
        if (!(candidate instanceof String path)
                || !path.startsWith("/")
                || path.startsWith("//")
                || path.startsWith("/access-denied")) {
            return "/";
        }
        return path;
    }
}
