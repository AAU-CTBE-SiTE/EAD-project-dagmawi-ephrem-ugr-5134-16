package com.jambridge.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jambridge.collaboration.dto.ApplicationDecisionResponse;
import com.jambridge.collaboration.entity.Application;
import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.Opportunity;
import com.jambridge.collaboration.entity.OpportunityRoleRequirement;
import com.jambridge.collaboration.entity.OpportunityStatus;
import com.jambridge.collaboration.entity.Project;
import com.jambridge.collaboration.exception.InvalidStateTransitionException;
import com.jambridge.collaboration.repository.ApplicationRepository;
import com.jambridge.collaboration.repository.NotificationRepository;
import com.jambridge.collaboration.repository.OpportunityRepository;
import com.jambridge.collaboration.repository.OpportunityRoleRequirementRepository;
import com.jambridge.collaboration.repository.ProjectMemberRepository;
import com.jambridge.collaboration.repository.ProjectRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RecruitmentConcurrencyIntegrationTest {

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private OpportunityRepository opportunityRepository;

    @Autowired
    private OpportunityRoleRequirementRepository roleRequirementRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @AfterEach
    void cleanup() {
        notificationRepository.deleteAll();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        applicationRepository.deleteAll();
        opportunityRepository.deleteAll();
    }

    @Test
    void concurrentAcceptsForSingleRemainingSlotNeverOverfill() throws Exception {
        UUID owner = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "One Slot Band", ExperienceLevel.ADVANCED, CollaborationMode.REMOTE);
        opp.setStatus(OpportunityStatus.OPEN);
        OpportunityRoleRequirement bassReq = new OpportunityRoleRequirement("BASSIST", 1);
        opp.addRoleRequirement(bassReq);
        opp = opportunityRepository.saveAndFlush(opp);

        Application app1 = applicationRepository.saveAndFlush(
                new Application(opp, bassReq, UUID.randomUUID(), "Pick me 1")
        );
        Application app2 = applicationRepository.saveAndFlush(
                new Application(opp, bassReq, UUID.randomUUID(), "Pick me 2")
        );

        ResultSummary summary = runConcurrently(
                () -> applicationService.acceptApplication(app1.getId(), owner),
                () -> applicationService.acceptApplication(app2.getId(), owner)
        );

        assertThat(summary.succeeded()).isEqualTo(1);
        assertThat(summary.conflicts()).isEqualTo(1);

        OpportunityRoleRequirement refreshedRole = roleRequirementRepository.findById(bassReq.getId()).orElseThrow();
        assertThat(refreshedRole.getFilledPositions()).isEqualTo(1);

        Opportunity refreshedOpp = opportunityRepository.findById(opp.getId()).orElseThrow();
        assertThat(refreshedOpp.getStatus()).isEqualTo(OpportunityStatus.FILLED);

        List<Project> projects = projectRepository.findAll();
        assertThat(projects).hasSize(1);
        assertThat(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projects.get(0).getId())).hasSize(2);
    }

    @Test
    void concurrentFirstAcceptsAcrossDifferentRolesCreateExactlyOneProject() throws Exception {
        UUID owner = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "Two Role Duo", ExperienceLevel.INTERMEDIATE, CollaborationMode.HYBRID);
        opp.setStatus(OpportunityStatus.OPEN);
        OpportunityRoleRequirement vocalReq = new OpportunityRoleRequirement("VOCALIST", 1);
        OpportunityRoleRequirement guitarReq = new OpportunityRoleRequirement("GUITARIST", 1);
        opp.addRoleRequirement(vocalReq);
        opp.addRoleRequirement(guitarReq);
        opp = opportunityRepository.saveAndFlush(opp);

        Application vocalApp = applicationRepository.saveAndFlush(
                new Application(opp, vocalReq, UUID.randomUUID(), "Vocalist")
        );
        Application guitarApp = applicationRepository.saveAndFlush(
                new Application(opp, guitarReq, UUID.randomUUID(), "Guitarist")
        );

        ResultSummary summary = runConcurrently(
                () -> applicationService.acceptApplication(vocalApp.getId(), owner),
                () -> applicationService.acceptApplication(guitarApp.getId(), owner)
        );

        assertThat(summary.succeeded()).isEqualTo(2);
        assertThat(summary.conflicts()).isZero();

        List<Project> projects = projectRepository.findAll();
        assertThat(projects).hasSize(1);
        assertThat(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projects.get(0).getId())).hasSize(3);
        assertThat(opportunityRepository.findById(opp.getId()).orElseThrow().getStatus())
                .isEqualTo(OpportunityStatus.FILLED);
    }

    @Test
    void concurrentDoubleAcceptOfSameApplicationSucceedsOnlyOnce() throws Exception {
        UUID owner = UUID.randomUUID();
        Opportunity opp = new Opportunity(owner, "Double Click Test", ExperienceLevel.BEGINNER, CollaborationMode.REMOTE);
        opp.setStatus(OpportunityStatus.OPEN);
        OpportunityRoleRequirement roleReq = new OpportunityRoleRequirement("DRUMMER", 2);
        opp.addRoleRequirement(roleReq);
        opp = opportunityRepository.saveAndFlush(opp);

        Application app = applicationRepository.saveAndFlush(
                new Application(opp, roleReq, UUID.randomUUID(), "Drummer")
        );

        ResultSummary summary = runConcurrently(
                () -> applicationService.acceptApplication(app.getId(), owner),
                () -> applicationService.acceptApplication(app.getId(), owner)
        );

        assertThat(summary.succeeded()).isEqualTo(1);
        assertThat(summary.conflicts()).isEqualTo(1);
        assertThat(roleRequirementRepository.findById(roleReq.getId()).orElseThrow().getFilledPositions())
                .isEqualTo(1);
    }

    private record ResultSummary(int succeeded, int conflicts) {
    }

    private static ResultSummary runConcurrently(CheckedSupplier first, CheckedSupplier second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> f1 = pool.submit(() -> executeTask(first, ready, start, succeeded, conflicts));
            Future<?> f2 = pool.submit(() -> executeTask(second, ready, start, succeeded, conflicts));
            ready.await();
            start.countDown();
            f1.get();
            f2.get();
        } finally {
            pool.shutdownNow();
        }
        return new ResultSummary(succeeded.get(), conflicts.get());
    }

    private static void executeTask(
            CheckedSupplier task,
            CountDownLatch ready,
            CountDownLatch start,
            AtomicInteger succeeded,
            AtomicInteger conflicts
    ) {
        ready.countDown();
        try {
            start.await();
            task.get();
            succeeded.incrementAndGet();
        } catch (InvalidStateTransitionException ex) {
            conflicts.incrementAndGet();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(ex);
        }
    }

    @FunctionalInterface
    private interface CheckedSupplier {
        ApplicationDecisionResponse get();
    }
}
