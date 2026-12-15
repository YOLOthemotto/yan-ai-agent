package com.ym.yanaiagent.config.chat;

import com.ym.yanaiagent.model.enums.CoachMode;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** 学习教练的模板版本和 Session 上下文预算。 */
@Validated
@ConfigurationProperties("app.chat")
public record CoachChatProperties(
        @DefaultValue("60s") Duration streamIdleTimeout,
        @DefaultValue("v1") @Pattern(regexp = "v[1-9][0-9]*") String promptVersion,
        @DefaultValue("EXPLAIN") CoachMode defaultMode,
        @DefaultValue("20") @Positive int recallEvents,
        @DefaultValue("4000") @Positive int historyTokenBudget) {
}
