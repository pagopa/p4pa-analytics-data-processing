package it.gov.pagopa.analytics.process.wf.analyticsdata.activity;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface AnalyticsDataProcessingActivity {

  @ActivityMethod
  String executeAnalyticsDataProcessingActivity();
}
