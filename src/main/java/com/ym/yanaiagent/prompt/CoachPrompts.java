package com.ym.yanaiagent.prompt;

import com.ym.yanaiagent.config.chat.CoachChatProperties;
import com.ym.yanaiagent.model.enums.CoachMode;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;

/** 启动时载入固定版本的通用和模式模板。 */
public final class CoachPrompts {

    private final EnumMap<CoachMode, String> templates = new EnumMap<>(CoachMode.class);
    private final CoachChatProperties properties;

    public CoachPrompts(CoachChatProperties properties) {
        this.properties = properties;
        String base = load("base");
        for (CoachMode mode : CoachMode.values()) {
            templates.put(mode, base + "\n\n" + load(mode.name().toLowerCase(Locale.ROOT)));
        }
    }

    public String text(CoachMode mode) {
        return templates.get(mode);
    }

    private String load(String name) {
        String path = "prompts/coach/" + properties.promptVersion() + "/" + name + ".txt";
        try {
            String text = new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).strip();
            if (text.isEmpty()) {
                throw new IllegalStateException("Empty coach prompt: " + path);
            }
            return text;
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load coach prompt: " + path, exception);
        }
    }
}
