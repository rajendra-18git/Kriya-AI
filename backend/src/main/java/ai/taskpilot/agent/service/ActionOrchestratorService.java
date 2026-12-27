package ai.taskpilot.agent.service;

import ai.taskpilot.agent.dto.AgentExecutionResponse;
import ai.taskpilot.agent.dto.AgentOverviewResponse;
import ai.taskpilot.agent.dto.ApplySubtasksRequest;
import ai.taskpilot.agent.dto.ApproveExecutionRequest;
import ai.taskpilot.agent.dto.ClarifyExecutionRequest;
import ai.taskpilot.agent.dto.ClassifyTaskRequest;
import ai.taskpilot.agent.dto.ClassifyTaskResponse;
import ai.taskpilot.agent.dto.CreateExecutionRequest;
import ai.taskpilot.agent.dto.NextActionRecommendation;
import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.tool.ActionTool;
import ai.taskpilot.common.PageResponse;
import ai.taskpilot.task.dto.TaskResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ActionOrchestratorService {

    List<ToolDefinitionResponse> listTools();

    ClassifyTaskResponse classify(UUID userId, ClassifyTaskRequest request);

    AgentExecutionResponse createAndRunExecution(UUID userId, CreateExecutionRequest request);

    PageResponse<AgentExecutionResponse> listExecutions(UUID userId, int page, int size);

    AgentExecutionResponse getExecution(UUID userId, UUID executionId);

    AgentExecutionResponse clarifyExecution(UUID userId, UUID executionId, ClarifyExecutionRequest request);

    AgentExecutionResponse approveExecution(UUID userId, UUID executionId, ApproveExecutionRequest request);

    AgentExecutionResponse retryExecution(UUID userId, UUID executionId);

    AgentExecutionResponse cancelExecution(UUID userId, UUID executionId);

    ActionTool.DownloadPayload downloadExecutionOutput(UUID userId, UUID executionId);

    TaskResponse applySubtasks(UUID userId, UUID executionId, ApplySubtasksRequest request);

    ActionTool.DownloadPayload exportDailyScheduleIcs(UUID userId, LocalDate date);

    AgentOverviewResponse getOverview(UUID userId);

    NextActionRecommendation getNextAction(UUID userId);
}
