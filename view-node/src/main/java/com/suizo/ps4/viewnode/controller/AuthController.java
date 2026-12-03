package com.suizo.ps4.viewnode.controller;

import com.suizo.ps4.grpc.auth.AuthResponse;
import com.suizo.ps4.grpc.auth.AuthServiceGrpc;
import com.suizo.ps4.grpc.auth.LoginRequest;
import com.suizo.ps4.grpc.auth.RegisterRequest;
import com.suizo.ps4.viewnode.CurrentUser;
import com.suizo.ps4.viewnode.util.GrpcErrorUtil;
import io.grpc.StatusRuntimeException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;



@Controller
public class AuthController {

    @GrpcClient("auth-service")
    private AuthServiceGrpc.AuthServiceBlockingStub authStub;



    @GetMapping("/")
    public String home(HttpSession session) {
        if (session != null && session.getAttribute(CurrentUser.SESSION_TOKEN_KEY) != null) {
            return "redirect:/dashboard";
        }
        return "redirect:/login";
    }



    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("error", error);
        }
        return "login";
    }



    //handles login
    @PostMapping("/login")

    public String handleLogin(
            @RequestParam String username,
            @RequestParam String password,
            HttpSession session,
            RedirectAttributes redirectAttributes) {


        try {


            // creates http request into protobuf (calls AuthServiceGrpc login then AuthGrpcService login)

            AuthResponse resp = authStub.login(
                    LoginRequest.newBuilder()
                            .setUsername(username)
                            .setPassword(password)
                            .build()
            );



            // assigns current user authStub's session token
//            @java.lang.Override
//            public java.lang.String getToken() {
//                java.lang.Object ref = token_;
//                if (ref instanceof java.lang.String) {
//                    return (java.lang.String) ref;
//                } else {
//                    com.google.protobuf.ByteString bs =
//                            (com.google.protobuf.ByteString) ref;
//                    java.lang.String s = bs.toStringUtf8();
//                    token_ = s;
//                    return s;
//                }
//            }

            session.setAttribute(CurrentUser.SESSION_TOKEN_KEY, resp.getToken()); // stores token


            return redirectByRole(resp.getRole()); // returns STUDNET/FACULTY/ADMIN and redirects


        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Auth service"));
            return "redirect:/login";
        }


    }



    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }



    @PostMapping("/register")
    public String handleRegister(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam String role,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {



            AuthResponse resp = authStub.register(
                    RegisterRequest.newBuilder()
                            .setUsername(username)
                            .setPassword(password)
                            .setRole(role)
                            .build()
            );


            session.setAttribute(CurrentUser.SESSION_TOKEN_KEY, resp.getToken());


            return redirectByRole(resp.getRole());


        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Auth service"));
            return "redirect:/register";
        }


    }



    @GetMapping("/dashboard")
    public String dashboard(HttpServletRequest request) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        return redirectByRole(user.role());
    }



    @PostMapping("/logout")
    public String logout(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login";
    }



    // user role redirects
    private String redirectByRole(String role) {
        return switch (role) {
            case "STUDENT" -> "redirect:/student/dashboard";
            case "FACULTY" -> "redirect:/faculty/dashboard";
            case "ADMIN"   -> "redirect:/admin/dashboard";
            default        -> "redirect:/login";
        };
    }
}