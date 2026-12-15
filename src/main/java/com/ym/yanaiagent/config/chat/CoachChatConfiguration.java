package com.ym.yanaiagent.config.chat;

import com.ym.yanaiagent.prompt.CoachPrompts;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 注册教练配置和应用启动时加载的模板。 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CoachChatProperties.class)
public class CoachChatConfiguration {

    @Bean
    CoachPrompts coachPrompts(CoachChatProperties properties) {
        return new CoachPrompts(properties);
    }
}
