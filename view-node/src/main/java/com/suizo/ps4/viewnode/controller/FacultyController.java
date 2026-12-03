package com.suizo.ps4.viewnode.controller;

import com.suizo.ps4.grpc.catalog.*;
import com.suizo.ps4.grpc.enrollment.*;
import com.suizo.ps4.grpc.grades.*;
import com.suizo.ps4.viewnode.CurrentUser;
import com.suizo.ps4.viewnode.util.GrpcErrorUtil;
import io.grpc.StatusRuntimeException;
import jakarta.servlet.http.HttpServletRequest;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/faculty")
public class FacultyController {

    @GrpcClient("catalog-service")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    @GrpcClient("grades-service")
    private GradesServiceGrpc.GradesServiceBlockingStub gradesStub;

    @GetMapping("/dashboard")
    public String dashboard(HttpServletRequest request, Model model) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        try {
            ListSectionsResponse resp = catalogStub.getSectionsByFaculty(
                    GetSectionsByFacultyRequest.newBuilder().setFacultyId(user.referenceId()).build()
            );
            model.addAttribute("sections", resp.getSectionsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("sections", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "faculty/dashboard";
    }

    @GetMapping("/grades")
    public String sectionGrades(
            @RequestParam String sectionId,
            HttpServletRequest request,
            Model model) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);

        try {
            SectionResponse section = catalogStub.getSectionsByFaculty(
                            GetSectionsByFacultyRequest.newBuilder().setFacultyId(user.referenceId()).build()
                    ).getSectionsList().stream()
                    .filter(s -> s.getSectionId().equals(sectionId))
                    .findFirst()
                    .orElse(null);
            model.addAttribute("section", section);
        } catch (StatusRuntimeException e) {
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }

        try {
            ListStudentsResponse roster = enrollmentStub.getSectionStudents(
                    GetSectionStudentsRequest.newBuilder().setSectionId(sectionId).build()
            );
            model.addAttribute("students", roster.getStudentsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("students", Collections.emptyList());
            if (!model.containsAttribute("error")) {
                model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
            }
        }

        Map<Integer, Double> gradeMap = new HashMap<>();
        try {
            ListGradesResponse grades = gradesStub.getSectionGrades(
                    GetSectionGradesRequest.newBuilder().setSectionId(sectionId).build()
            );
            for (var g : grades.getGradesList()) {
                gradeMap.put(g.getStudentId(), g.getGrade());
            }
        } catch (StatusRuntimeException e) {
            if (!model.containsAttribute("error")) {
                model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Grades service"));
            }
        }
        model.addAttribute("gradeMap", gradeMap);

        return "faculty/grades";
    }

    @PostMapping("/grades")
    public String uploadGrade(
            @RequestParam int studentNumber,
            @RequestParam String subjectId,
            @RequestParam String sectionId,
            @RequestParam double gradeValue,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);
        try {
            gradesStub.uploadGrade(
                    UploadGradeRequest.newBuilder()
                            .setStudentNumber(studentNumber)
                            .setSubjectId(subjectId)
                            .setSectionId(sectionId)
                            .setFacultyId(user.referenceId())
                            .setGradeValue(gradeValue)
                            .build()
            );
            redirectAttributes.addFlashAttribute("success",
                    "Saved grade " + gradeValue + " for student " + studentNumber);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Grades service"));
        }
        return "redirect:/faculty/grades?sectionId=" + sectionId;
    }

    @PostMapping("/grades/async")
    @ResponseBody
    public ResponseEntity<?> saveGradeAsync(
            @RequestParam int studentNumber,
            @RequestParam String subjectId,
            @RequestParam String sectionId,
            @RequestParam double gradeValue,
            HttpServletRequest request) {
        Map<String, Object> body = new HashMap<>();

        if (gradeValue < 1.0 || gradeValue > 5.0) {
            body.put("status", "ERROR");
            body.put("message", "Grade must be between 1.00 and 5.00.");
            return ResponseEntity.badRequest().body(body);
        }

        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_USER_ATTR);

        try {
            gradesStub.uploadGrade(
                    UploadGradeRequest.newBuilder()
                            .setStudentNumber(studentNumber)
                            .setSubjectId(subjectId)
                            .setSectionId(sectionId)
                            .setFacultyId(user.referenceId())
                            .setGradeValue(gradeValue)
                            .build()
            );

            body.put("status", "SAVED");
            body.put("message", "Saved");
            return ResponseEntity.ok(body);
        } catch (StatusRuntimeException e) {
            String msg = GrpcErrorUtil.toUserMessage(e, "Grades service");
            body.put("message", msg);

            if (GrpcErrorUtil.isTransientFailure(e)) {
                body.put("status", "QUEUED");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
            }

            body.put("status", "ERROR");
            return ResponseEntity.badRequest().body(body);
        }
    }
}