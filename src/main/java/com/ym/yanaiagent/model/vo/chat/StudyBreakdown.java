package com.ym.yanaiagent.model.vo.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 一次学习问答生成的结论、要点和练习。 */
public record StudyBreakdown(
        @NotBlank @Size(max = 600) String summary,
        @NotEmpty @Size(max = 5) List<@NotBlank @Size(max = 400) String> keyPoints,
        @NotBlank @Size(max = 600) String exercise) {
}
