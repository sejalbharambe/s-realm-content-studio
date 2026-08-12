package com.srealm.contentstudio.config;

import com.srealm.contentstudio.service.BatchProcessingProperties;
import java.util.concurrent.Executor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class BatchExecutorConfiguration {
  @Bean(name = "weeklyBatchExecutor")
  public Executor weeklyBatchExecutor(BatchProcessingProperties properties) {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(properties.getConcurrency());
    executor.setMaxPoolSize(properties.getConcurrency());
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("weekly-batch-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(30);
    executor.initialize();
    return executor;
  }
}
