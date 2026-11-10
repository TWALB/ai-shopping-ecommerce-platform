package com.digitalmall.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 开启定时任务支持。
 *
 * <p>目前只有超时关单一个任务（{@code task.OrderTimeoutTask}）。
 * 单独成类而不是直接标注在启动类上，是为了让「系统里有定时任务」这件事在代码结构里可见。
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
