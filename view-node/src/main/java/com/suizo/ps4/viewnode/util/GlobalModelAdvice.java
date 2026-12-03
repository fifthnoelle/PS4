package com.suizo.ps4.viewnode.util;

import com.suizo.ps4.viewnode.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    @ModelAttribute("currentUser")
    public CurrentUser currentUser(HttpServletRequest request) {
        return (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
    }
}