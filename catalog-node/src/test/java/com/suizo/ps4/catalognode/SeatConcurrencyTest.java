package com.suizo.ps4.catalognode;

import com.suizo.ps4.catalognode.domain.*;
import com.suizo.ps4.grpc.enrollment.EnrollmentServiceGrpc;
import com.suizo.ps4.grpc.enrollment.FacultyExistsResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalTime;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
class SeatConcurrencyTest {

    @Autowired
    private CatalogDomainService catalogDomainService;

    @BeforeEach
    void stubEnrollmentClient() {
        var mockEnrollmentStub = Mockito.mock(EnrollmentServiceGrpc.EnrollmentServiceBlockingStub.class);
        when(mockEnrollmentStub.verifyFacultyExists(any()))
                .thenReturn(FacultyExistsResponse.newBuilder().setExists(true).build());

        CatalogDomainService targetService = AopTestUtils.getTargetObject(catalogDomainService);
        ReflectionTestUtils.setField(targetService, "enrollmentStub", mockEnrollmentStub);
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
    }

    @Test
    void tenConcurrentStudentsCompetingForOneSeat_onlyOneSucceeds() throws InterruptedException {
        String suffix = uniqueSuffix();
        String roomId = "R" + suffix;
        String subjectId = "SUB" + suffix;
        String sectionId = "SEC" + suffix;

        catalogDomainService.createRoom(roomId, 1);
        catalogDomainService.createSubject(subjectId, Collections.emptyList());
        Schedule schedule = new Schedule(Days.MTH, new Period(LocalTime.of(8, 30), LocalTime.of(10, 0)));
        catalogDomainService.createSection(sectionId, subjectId, schedule, roomId, 99901);

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger rejections = new AtomicInteger(0);

        for (int i = 1; i <= threads; i++) {
            final int studentId = 9000 + i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    startGun.await();
                    catalogDomainService.reserveSeat(sectionId, studentId);
                    successes.incrementAndGet();
                } catch (CapacityException e) {
                    rejections.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        startGun.countDown();
        done.await(10, TimeUnit.SECONDS);
        pool.shutdown();

        Section finalSection = catalogDomainService.getActiveSection(sectionId);
        assertEquals(1, successes.get(), "Exactly 1 student should win the single seat");
        assertEquals(9, rejections.get(), "The other 9 students should get CapacityException");
        assertEquals(1, finalSection.getNumberOfStudents(), "Seat count must never exceed room capacity");
    }

    @Test
    void duplicateRetriesForSameStudent_areIdempotent() throws InterruptedException {
        String suffix = uniqueSuffix();
        String roomId = "R" + suffix;
        String subjectId = "SUB" + suffix;
        String sectionId = "SEC" + suffix;

        catalogDomainService.createRoom(roomId, 5);
        catalogDomainService.createSubject(subjectId, Collections.emptyList());
        Schedule schedule = new Schedule(Days.TF, new Period(LocalTime.of(13, 0), LocalTime.of(14, 30)));
        catalogDomainService.createSection(sectionId, subjectId, schedule, roomId, 99902);

        int retries = 5;
        ExecutorService pool = Executors.newFixedThreadPool(retries);
        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(retries);

        for (int i = 0; i < retries; i++) {
            pool.submit(() -> {
                try {
                    startGun.await();
                    catalogDomainService.reserveSeat(sectionId, 202602);
                } catch (Exception ignored) {
                } finally {
                    done.countDown();
                }
            });
        }

        startGun.countDown();
        done.await(10, TimeUnit.SECONDS);
        pool.shutdown();

        Section finalSection = catalogDomainService.getActiveSection(sectionId);
        assertEquals(1, finalSection.getNumberOfStudents(), "Retrying the same student must only count as 1 seat");
    }
}