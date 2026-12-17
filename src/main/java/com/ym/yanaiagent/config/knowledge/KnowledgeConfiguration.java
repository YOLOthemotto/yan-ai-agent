package com.ym.yanaiagent.config.knowledge;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * 仅在 pgvector Profile 中注册个人知识库配置。
 */
@Configuration(proxyBeanMethods = false)
@Profile("session-postgres")
@EnableConfigurationProperties(KnowledgeProperties.class)
public class KnowledgeConfiguration {
}
