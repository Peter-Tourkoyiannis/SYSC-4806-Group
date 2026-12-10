package com.SYSC4806.MiniShopifyApp.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class AppAccessDeniedHandler implements AccessDeniedHandler {

    public static final String RETRY_PATH = "accessDeniedRetryPath";
    public static final String CURRENT_ROLE = "accessDeniedCurrentRole";
    public static final String REQUIRED_ROLE = "accessDeniedRequiredRole";
    public static final String MESSAGE = "accessDeniedMessage";

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        HttpSession session = request.getSession(true);
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (request.getQueryString() != null) {
            path += "?" + request.getQueryString();
        }

        session.setAttribute(RETRY_PATH, path);
        session.setAttribute(CURRENT_ROLE, currentRole());
        session.setAttribute(REQUIRED_ROLE, requiredRole(path, exception));
        if (exception instanceof CsrfException) {
            session.setAttribute(MESSAGE, "We couldn't verify this request. Return to the form and try again.");
        } else if (path.startsWith("/orders/")) {
            session.setAttribute(MESSAGE, "You do not have permission to view this order.");
        } else {
            session.removeAttribute(MESSAGE);
        }
        response.sendRedirect(request.getContextPath() + "/access-denied");
    }

    private String currentRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return "Guest";
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElse("User");
    }

    private String requiredRole(String path, AccessDeniedException exception) {
        if ("A merchant account is required.".equals(exception.getMessage())) {
            return "MERCHANT PROFILE";
        }
        if (path.matches("/merchant/shops/\\d+/(dashboard|edit|sales)(\\?.*)?")) {
            return "SHOP OWNER";
        }
        return "MERCHANT";
    }
}
