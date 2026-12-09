package it.gov.pagopa.analytics.process.wf.analyticsdata.activity;

import io.temporal.spring.boot.ActivityImpl;
import it.gov.pagopa.analytics.process.exception.NotRetryableActivityException;
import it.gov.pagopa.analytics.process.service.CommandExecutor;
import it.gov.pagopa.analytics.process.utils.TaskQueueConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@Slf4j
@ActivityImpl(taskQueues = TaskQueueConstants.TASK_QUEUE_DATA_PROCESSING)
public class AnalyticsDataProcessingActivityImpl implements AnalyticsDataProcessingActivity {

  private final CommandExecutor commandExecutor;

  public AnalyticsDataProcessingActivityImpl(CommandExecutor commandExecutor) {
    this.commandExecutor = commandExecutor;
  }

  @Override
  public String executeAnalyticsDataProcessingActivity() {
    log.info("Executing AnalyticsDataProcessing activity");
//    String[] dbtCommand = new String[]{"/app/script/dbt_execute.sh"}; // TODO: uncomment after test
//    Integer exitStatus = commandExecutor.executeCommandActivity(dbtCommand); // TODO: uncomment after test
    Integer exitStatus = 1; // TODO: remove after test
    if (!Objects.equals(0, exitStatus)) {
      throw new NotRetryableActivityException("Command failed with exitStatus: " + exitStatus);
    }
    return "Command executed with exitStatus:" + exitStatus;
  }
}
