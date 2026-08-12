package com.srealm.contentstudio.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.batch-render")
public class BatchProcessingProperties {
  private int concurrency = 1;
  public int getConcurrency() { return concurrency; }
  public void setConcurrency(int value) { concurrency = Math.max(1, value); }
}
