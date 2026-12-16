package com.ym.yanaiagent.service.conversation.support;

public final class ConversationTitles {
    private static final int MAX_CODE_POINTS = 24;

    private ConversationTitles() {
    }

    public static String shorten(String text) {
        String line = text.replaceAll("(?U)\\s+", " ").strip();
        if (line.codePointCount(0, line.length()) <= MAX_CODE_POINTS) {
            return line;
        }
        return line.substring(0, line.offsetByCodePoints(0, MAX_CODE_POINTS - 1)) + "…";
    }
}
