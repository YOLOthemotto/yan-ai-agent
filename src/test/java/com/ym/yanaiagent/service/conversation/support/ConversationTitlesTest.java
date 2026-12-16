package com.ym.yanaiagent.service.conversation.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationTitlesTest {
    @Test
    void normalizesWhitespaceAndTruncatesByCodePoint() {
        String prefix = "题".repeat(22) + "😀";
        assertThat(ConversationTitles.shorten("  问\n\t　题  ")).isEqualTo("问 题");
        assertThat(ConversationTitles.shorten(prefix + "甲")).isEqualTo(prefix + "甲");
        assertThat(ConversationTitles.shorten(prefix + "甲乙")).isEqualTo(prefix + "…");
    }
}
