package ai.taskpilot.scheduler.service;

import ai.taskpilot.scheduler.dto.ConfirmPlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanResponse;
import ai.taskpilot.scheduler.dto.PlannerResponse;
import java.time.LocalDate;
import java.util.UUID;

public interface PlannerService {
    PlannerResponse getPlan(UUID userId, LocalDate date);
    GeneratePlanResponse generateProposal(UUID userId, GeneratePlanRequest request);
    PlannerResponse confirmPlan(UUID userId, ConfirmPlanRequest request);
}
