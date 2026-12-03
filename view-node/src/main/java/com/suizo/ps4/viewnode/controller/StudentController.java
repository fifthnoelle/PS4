package com.suizo.ps4.viewnode.controller;

import com.suizo.ps4.grpc.catalog.*;
import com.suizo.ps4.grpc.enrollment.*;
import com.suizo.ps4.grpc.grades.*;
import com.suizo.ps4.viewnode.CurrentUser;
import com.suizo.ps4.viewnode.util.GrpcErrorUtil;
import io.grpc.StatusRuntimeException;
import jakarta.servlet.http.HttpServletRequest;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
@RequestMapping("/student")
public class StudentController {

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    @GrpcClient("grades-service")
    private GradesServiceGrpc.GradesServiceBlockingStub gradesStub;

    @GrpcClient("catalog-service")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;



    @GetMapping("/dashboard")
    public String dashboard(HttpServletRequest request, Model model) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        try {
            StudentProfileResponse profile = enrollmentStub.getStudentProfile(
                    GetStudentRequest.newBuilder().setStudentId(user.referenceId()).build()
            );
            model.addAttribute("studentName", profile.getFirstname() + " " + profile.getLastname());
            model.addAttribute("enrolledSections", profile.getEnrolledSectionsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("studentName", user.username());
            model.addAttribute("enrolledSections", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "student/dashboard";
    }



    @GetMapping("/enlist")
    public String enlistPage(HttpServletRequest request, Model model) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);

        try {
            ListSectionsResponse resp = catalogStub.listSections(ListSectionsRequest.newBuilder().build());
            model.addAttribute("availableSections", resp.getSectionsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("availableSections", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }

        Set<String> enrolledIds = new HashSet<>();
        try {
            StudentProfileResponse profile = enrollmentStub.getStudentProfile(
                    GetStudentRequest.newBuilder().setStudentId(user.referenceId()).build()
            );
            for (var sec : profile.getEnrolledSectionsList()) {
                enrolledIds.add(sec.getSectionId());
            }
        } catch (StatusRuntimeException e) {
            if (!model.containsAttribute("error")) {
                model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
            }
        }
        model.addAttribute("enrolledIds", enrolledIds);

        return "student/enlist";
    }

    @PostMapping("/enlist")
    public String enlistSections(
            @RequestParam(value = "sectionIds", required = false) List<String> sectionIds,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        if (sectionIds == null || sectionIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Please select at least one section to enlist.");
            return "redirect:/student/enlist";
        }

        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        List<String> enlisted = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (String sectionId : sectionIds) {
            try {
                enrollmentStub.enlistSection(
                        EnlistmentRequest.newBuilder()
                                .setStudentId(user.referenceId())
                                .setSectionId(sectionId)
                                .build()
                );
                enlisted.add(sectionId);
            } catch (StatusRuntimeException e) {
                errors.add(sectionId + ": " + GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
            }
        }

        if (!enlisted.isEmpty()) {
            redirectAttributes.addFlashAttribute("success", "Enlisted in: " + String.join(", ", enlisted));
        }
        if (!errors.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", String.join(" | ", errors));
            return "redirect:/student/enlist";
        }
        return "redirect:/student/dashboard";
    }

    @PostMapping("/drop")
    public String dropSection(
            @RequestParam String sectionId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        try {
            enrollmentStub.dropSection(
                    EnlistmentRequest.newBuilder()
                            .setStudentId(user.referenceId())
                            .setSectionId(sectionId)
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Dropped section " + sectionId);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/student/dashboard";
    }

    @GetMapping("/grades")
    public String gradesPage(HttpServletRequest request, Model model) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        try {
            ListGradesResponse resp = gradesStub.getStudentGrades(
                    GetGradesRequest.newBuilder().setStudentNumber(user.referenceId()).build()
            );
            model.addAttribute("grades", resp.getGradesList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("grades", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Grades service"));
        }
        return "student/grades";
    }
}