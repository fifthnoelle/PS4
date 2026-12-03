package com.suizo.ps4.viewnode.controller;

import com.suizo.ps4.grpc.catalog.*;
import com.suizo.ps4.grpc.enrollment.*;
import com.suizo.ps4.viewnode.util.GrpcErrorUtil;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @GrpcClient("catalog-service")
    private CatalogServiceGrpc.CatalogServiceBlockingStub catalogStub;

    @GrpcClient("enrollment-service")
    private EnrollmentServiceGrpc.EnrollmentServiceBlockingStub enrollmentStub;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        List<String> errors = new ArrayList<>();

        // 1. Catalog data (isolated)
        try {
            model.addAttribute("rooms", catalogStub.listRooms(ListRoomsRequest.newBuilder().build()).getRoomsList());
            model.addAttribute("subjects", catalogStub.listSubjects(ListSubjectsRequest.newBuilder().build()).getSubjectsList());
            model.addAttribute("sections", catalogStub.listSections(ListSectionsRequest.newBuilder().build()).getSectionsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("rooms", Collections.emptyList());
            model.addAttribute("subjects", Collections.emptyList());
            model.addAttribute("sections", Collections.emptyList());
            errors.add(GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }

        // 2. Enrollment data (isolated)
        try {
            model.addAttribute("students", enrollmentStub.listStudents(ListStudentsRequest.newBuilder().build()).getStudentsList());
            model.addAttribute("facultyList", enrollmentStub.listFaculty(ListFacultyRequest.newBuilder().build()).getFacultyList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("students", Collections.emptyList());
            model.addAttribute("facultyList", Collections.emptyList());
            errors.add(GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }

        if (!errors.isEmpty()) {
            model.addAttribute("error", String.join(" | ", errors));
        }
        return "admin/dashboard";
    }

    // --- SUBJECTS ---

    @GetMapping("/subjects")
    public String subjectsPage(Model model) {
        try {
            model.addAttribute("subjects", catalogStub.listSubjects(ListSubjectsRequest.newBuilder().build()).getSubjectsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("subjects", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "admin/subjects";
    }

    @PostMapping("/subjects")
    public String createSubject(
            @RequestParam String subjectId,
            @RequestParam(value = "prerequisites", required = false) List<String> prerequisites,
            RedirectAttributes redirectAttributes) {
        try {
            catalogStub.createSubject(
                    CreateSubjectRequest.newBuilder()
                            .setSubjectId(subjectId.trim().toUpperCase())
                            .addAllPrerequisiteIds(prerequisites != null ? prerequisites : Collections.emptyList())
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created subject " + subjectId.trim().toUpperCase());
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/subjects";
    }

    @PostMapping("/subjects/remove")
    public String removeSubject(@RequestParam String subjectId, RedirectAttributes redirectAttributes) {
        try {
            var resp = catalogStub.removeSubject(RemoveSubjectRequest.newBuilder().setSubjectId(subjectId).build());
            flashStatus(resp.getSuccess(), resp.getMessage(), redirectAttributes);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/subjects";
    }

    // --- ROOMS ---

    @GetMapping("/rooms")
    public String roomsPage(Model model) {
        try {
            model.addAttribute("rooms", catalogStub.listRooms(ListRoomsRequest.newBuilder().build()).getRoomsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("rooms", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "admin/rooms";
    }

    @PostMapping("/rooms")
    public String createRoom(
            @RequestParam String roomId,
            @RequestParam int capacity,
            RedirectAttributes redirectAttributes) {
        try {
            catalogStub.createRoom(
                    CreateRoomRequest.newBuilder()
                            .setRoomId(roomId.trim().toUpperCase())
                            .setCapacity(capacity)
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created room " + roomId.trim().toUpperCase());
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/rooms";
    }

    @PostMapping("/rooms/remove")
    public String removeRoom(@RequestParam String roomId, RedirectAttributes redirectAttributes) {
        try {
            var resp = catalogStub.removeRoom(RemoveRoomRequest.newBuilder().setRoomId(roomId).build());
            flashStatus(resp.getSuccess(), resp.getMessage(), redirectAttributes);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/rooms";
    }

    // --- SECTIONS ---

    @GetMapping("/sections")
    public String sectionsPage(Model model) {
        try {
            model.addAttribute("sections", catalogStub.listSections(ListSectionsRequest.newBuilder().build()).getSectionsList());
            model.addAttribute("subjects", catalogStub.listSubjects(ListSubjectsRequest.newBuilder().build()).getSubjectsList());
            model.addAttribute("rooms", catalogStub.listRooms(ListRoomsRequest.newBuilder().build()).getRoomsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("sections", Collections.emptyList());
            model.addAttribute("subjects", Collections.emptyList());
            model.addAttribute("rooms", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }

        try {
            model.addAttribute("facultyList", enrollmentStub.listFaculty(ListFacultyRequest.newBuilder().build()).getFacultyList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("facultyList", Collections.emptyList());
            if (!model.containsAttribute("error")) {
                model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
            }
        }
        return "admin/sections";
    }

    @PostMapping("/sections")
    public String createSection(
            @RequestParam String sectionId,
            @RequestParam String subjectId,
            @RequestParam String days,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam String roomId,
            @RequestParam int facultyId,
            RedirectAttributes redirectAttributes) {
        try {
            ScheduleProto schedule = ScheduleProto.newBuilder()
                    .setDays(DaysProto.valueOf(days.trim().toUpperCase()))
                    .setStartTime(startTime.trim())
                    .setEndTime(endTime.trim())
                    .build();

            catalogStub.createSection(
                    CreateSectionRequest.newBuilder()
                            .setSectionId(sectionId.trim().toUpperCase())
                            .setSubjectId(subjectId.trim().toUpperCase())
                            .setSchedule(schedule)
                            .setRoomId(roomId.trim().toUpperCase())
                            .setFacultyId(facultyId)
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created section " + sectionId.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", "Invalid days selection: " + days);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/sections";
    }

    @PostMapping("/sections/remove")
    public String removeSection(@RequestParam String sectionId, RedirectAttributes redirectAttributes) {
        try {
            var resp = catalogStub.removeSection(RemoveSectionRequest.newBuilder().setSectionId(sectionId).build());
            flashStatus(resp.getSuccess(), resp.getMessage(), redirectAttributes);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
        }
        return "redirect:/admin/sections";
    }

    // --- STUDENTS ---

    @GetMapping("/students")
    public String studentsPage(Model model) {
        try {
            model.addAttribute("students", enrollmentStub.listStudents(ListStudentsRequest.newBuilder().build()).getStudentsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("students", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }

        try {
            model.addAttribute("subjects", catalogStub.listSubjects(ListSubjectsRequest.newBuilder().build()).getSubjectsList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("subjects", Collections.emptyList());
            if (!model.containsAttribute("error")) {
                model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Catalog service"));
            }
        }
        return "admin/students";
    }

    @PostMapping("/students")
    public String createStudent(
            @RequestParam int studentId,
            @RequestParam String firstname,
            @RequestParam String lastname,
            @RequestParam(value = "subjectsTaken", required = false) List<String> subjectsTaken,
            RedirectAttributes redirectAttributes) {
        try {
            enrollmentStub.createStudent(
                    CreateStudentRequest.newBuilder()
                            .setStudentId(studentId)
                            .setFirstname(firstname.trim())
                            .setLastname(lastname.trim())
                            .addAllSubjectsTaken(subjectsTaken != null ? subjectsTaken : Collections.emptyList())
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created student profile " + studentId);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/admin/students";
    }

    @PostMapping("/students/remove")
    public String removeStudent(@RequestParam int studentId, RedirectAttributes redirectAttributes) {
        try {
            var resp = enrollmentStub.removeStudent(GetStudentRequest.newBuilder().setStudentId(studentId).build());
            flashStatus(resp.getSuccess(), resp.getMessage(), redirectAttributes);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/admin/students";
    }

    // --- FACULTY ---

    @GetMapping("/faculty")
    public String facultyPage(Model model) {
        try {
            model.addAttribute("facultyList", enrollmentStub.listFaculty(ListFacultyRequest.newBuilder().build()).getFacultyList());
        } catch (StatusRuntimeException e) {
            model.addAttribute("facultyList", Collections.emptyList());
            model.addAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "admin/faculty";
    }

    @PostMapping("/faculty")
    public String createFaculty(
            @RequestParam int facultyId,
            @RequestParam String firstname,
            @RequestParam String lastname,
            RedirectAttributes redirectAttributes) {
        try {
            enrollmentStub.createFaculty(
                    CreateFacultyRequest.newBuilder()
                            .setFacultyId(facultyId)
                            .setFirstname(firstname.trim())
                            .setLastname(lastname.trim())
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created faculty profile " + facultyId);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/admin/faculty";
    }

    @PostMapping("/faculty/remove")
    public String removeFaculty(@RequestParam int facultyId, RedirectAttributes redirectAttributes) {
        try {
            var resp = enrollmentStub.removeFaculty(GetFacultyRequest.newBuilder().setFacultyId(facultyId).build());
            flashStatus(resp.getSuccess(), resp.getMessage(), redirectAttributes);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/admin/faculty";
    }

    // --- ADMINS ---

    @GetMapping("/admins")
    public String adminsPage() {
        return "admin/admins";
    }

    @PostMapping("/admins")
    public String createAdmin(
            @RequestParam int adminId,
            @RequestParam String firstname,
            @RequestParam String lastname,
            RedirectAttributes redirectAttributes) {
        try {
            enrollmentStub.createAdmin(
                    CreateAdminRequest.newBuilder()
                            .setAdminId(adminId)
                            .setFirstname(firstname.trim())
                            .setLastname(lastname.trim())
                            .build()
            );
            redirectAttributes.addFlashAttribute("success", "Created admin profile " + adminId);
        } catch (StatusRuntimeException e) {
            redirectAttributes.addFlashAttribute("error", GrpcErrorUtil.toUserMessage(e, "Enrollment service"));
        }
        return "redirect:/admin/admins";
    }

    private List<String> parseCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                .map(s -> s.trim().toUpperCase())
                .filter(s -> !s.isBlank())
                .toList();
    }

    private void flashStatus(boolean success, String message, RedirectAttributes redirectAttributes) {
        if (success) {
            redirectAttributes.addFlashAttribute("success", message);
        } else {
            redirectAttributes.addFlashAttribute("error", message);
        }
    }
}