package it.gov.pagopa.analytics.process;

import com.uber.m3.tally.NoopScope;
import io.temporal.api.common.v1.WorkflowExecution;
import io.temporal.api.enums.v1.WorkflowExecutionStatus;
import io.temporal.api.workflow.v1.WorkflowExecutionInfo;
import io.temporal.client.WorkflowClient;
import io.temporal.internal.client.WorkflowClientHelper;
import it.gov.pagopa.analytics.process.dto.generated.WorkflowCreatedDTO;
import it.gov.pagopa.analytics.process.exception.NotRetryableActivityException;
import it.gov.pagopa.analytics.process.service.CommandExecutor;
import it.gov.pagopa.analytics.process.wf.analyticsdata.AnalyticsDataProcessScheduler;
import it.gov.pagopa.analytics.process.wf.analyticsdata.AnalyticsDataProcessWFClient;
import it.gov.pagopa.analytics.process.wf.analyticsdata.activity.AnalyticsDataProcessingActivity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.Set;

import static org.mockito.Mockito.*;

@SpringBootTest(classes = {AnalyticsDataProcessingApplication.class})
@TestPropertySource(properties = {
  "spring.temporal.test-server.enabled: true",

  "workflow.analytics-data-process.retry-maximum-attempts: 3",
  "workflow.analytics-data-process.retry-initial-interval-in-millis: 100",
  "workflow.analytics-data-process.retry-backoff-coefficient: 1",
  "workflow.analytics-data-process.start-to-close-timeout-in-seconds: 100"
})
class TemporalSpringBootIntegrationTest {

  /** <a href="https://docs.temporal.io/workflows#status">Closed statuses</a> */
  private final Set<WorkflowExecutionStatus> wfTerminationStatuses = Set.of(
    WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_COMPLETED,
    WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_FAILED,
    WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_TERMINATED,
    WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_CANCELED
  );

  @Autowired
  private WorkflowClient temporalClient;
  @Value("${spring.temporal.namespace}")
  private String temporalNamespace;

  // disabling scheduling due to temporal test server not support
  @MockitoBean
  private AnalyticsDataProcessScheduler analyticsDataProcessSchedulerMock;

  @MockitoSpyBean
  private AnalyticsDataProcessingActivity activitySpy;
  @MockitoBean
  private CommandExecutor commandExecutor;

  @Autowired
  private AnalyticsDataProcessWFClient workflowClient;

  @AfterEach
  void verifyNoMoreInteractions(){
    Mockito.verifyNoMoreInteractions(
      commandExecutor,
      activitySpy
    );
  }

  @Test
  void givenSuccessfulUseCaseWhenExecuteWfThenInvokeAllActivities() {
    when(commandExecutor.executeCommandActivity(any(String[].class))).thenReturn(0);
    WorkflowCreatedDTO wfExec = workflowClient.processAnalyticsData();

    waitUntilWfCompletion(wfExec);

    verify(activitySpy).executeAnalyticsDataProcessingActivity();
    verify(commandExecutor).executeCommandActivity(any(String[].class));
  }

  @Test
  void givenNotRetryableExceptionExtensionWhenExecuteWfThenStopExecutionWithoutRetries() {
    when(commandExecutor.executeCommandActivity(any(String[].class)))
      .thenThrow(new NotRetryableActivityException("extension"){});

    WorkflowCreatedDTO wfExec = workflowClient.processAnalyticsData();
    waitUntilWfFailed(wfExec);

    verify(activitySpy).executeAnalyticsDataProcessingActivity();
    verify(commandExecutor).executeCommandActivity(any(String[].class));
  }

  @Test
  void givenRetryableExceptionWhenExecuteWfThenRetryActivityUntilMax() {
    when(commandExecutor.executeCommandActivity(any(String[].class)))
      .thenThrow(new RuntimeException("RetryableActivityException"));

    WorkflowCreatedDTO wfExec = workflowClient.processAnalyticsData();
    waitUntilWfFailed(wfExec);

    verify(activitySpy, times(3)).executeAnalyticsDataProcessingActivity();
    verify(commandExecutor, times(3)).executeCommandActivity(any(String[].class));
  }

  // PRIVATE METHODS
  private void waitUntilWfCompletion(WorkflowCreatedDTO wfExec) {
    waitUntilWfStatus(wfExec.getWorkflowId(), WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_COMPLETED);
  }

  private void waitUntilWfFailed(WorkflowCreatedDTO wfExec) {
    waitUntilWfStatus(wfExec.getWorkflowId(), WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_FAILED);
  }

  private void waitUntilWfStatus(String workflowId, WorkflowExecutionStatus status) {
    WorkflowExecutionInfo info;
    do {
      info = WorkflowClientHelper.describeWorkflowInstance(temporalClient.getWorkflowServiceStubs(), temporalNamespace, WorkflowExecution.newBuilder().setWorkflowId(workflowId).build(), new NoopScope());
    } while (!wfTerminationStatuses.contains(info.getStatus()));

    Assertions.assertEquals(status, info.getStatus());
  }
}


