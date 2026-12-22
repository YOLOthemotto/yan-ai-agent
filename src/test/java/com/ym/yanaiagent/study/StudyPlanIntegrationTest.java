package com.ym.yanaiagent.study;

import com.ym.yanaiagent.service.study.StudyPlanService;
import com.ym.yanaiagent.service.study.model.dto.StudyGoalInput;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanChange;
import com.ym.yanaiagent.service.study.model.dto.StudyPlanDraft;
import com.ym.yanaiagent.service.study.model.enums.StudyPlanStatus;
import com.ym.yanaiagent.service.study.model.enums.StudyTaskStatus;
import com.ym.yanaiagent.service.study.model.vo.StudyPlanView;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 使用本地 PostgreSQL 和模拟 ChatModel 验证阶段六的实际持久化行为。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "session-postgres"})
@Transactional
class StudyPlanIntegrationTest {

    private static final String PATH = "/v1/study-plans";
    private static final LocalDate START = LocalDate.of(2030, 1, 1);
    private static final StudyGoalInput GOAL = new StudyGoalInput("学习 Spring AI", START, START.plusDays(3));

    @Autowired
    private StudyPlanService plans;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ChatModel model;

    @Test
    void generationValidatesTypedDatesAndNeverPersistsSuccessOrFailure() throws Exception {
        long before = planCount();
        when(model.getOptions()).thenCallRealMethod();
        String output = """
                {"title":"Spring AI","tasks":[{"stage":"基础","title":"使用 ChatClient","dueDate":"2030-01-01",
                "estimatedMinutes":30,"acceptance":"完成一次模拟请求"}]}
                """;
        when(model.call(any(Prompt.class))).thenReturn(modelReply(output),
                modelReply(output.replace("2030-01-01", "2030-01-05")),
                modelReply(output.replace("\"estimatedMinutes\":30", "\"estimatedMinutes\":0")),
                modelReply("not JSON"));
        String input = """
                {"description":"学习 Spring AI","startDate":"2030-01-01","endDate":"2030-01-04"}
                """;
        mvc.perform(post(PATH + "/generate").contentType("application/json").content(input))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outline.tasks[0].dueDate").value("2030-01-01"))
                .andExpect(jsonPath("$.data.outline.tasks[0].estimatedMinutes").value(30));
        for (int i = 0; i < 3; i++) {
            mvc.perform(post(PATH + "/generate").contentType("application/json").content(input))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.code").value(50200));
        }
        assertThat(planCount()).isEqualTo(before);
    }

    @Test
    void editingConfirmingAndRecordingUseActualDbStateAndKeepRescheduleHistory() throws Exception {
        var draft = plans.create(draft("初稿"));
        assertThat(draft.plan().status()).isEqualTo(StudyPlanStatus.DRAFT);
        long id = Long.parseLong(draft.plan().id());
        assertThat(id).isGreaterThan(9_007_199_254_740_991L);

        var edited = plans.edit(id, new StudyPlanChange.Edit(0, draft("修改后")));
        assertThat(edited.plan().version()).isOne();
        var confirmed = plans.confirm(id, new StudyPlanChange.Confirm(1));
        assertThat(confirmed.plan().status()).isEqualTo(StudyPlanStatus.CONFIRMED);

        long first = Long.parseLong(confirmed.tasks().getFirst().id());
        long second = Long.parseLong(confirmed.tasks().getLast().id());
        var postponed = plans.changeTask(id, first, new StudyPlanChange.Task(2, StudyTaskStatus.POSTPONED,
                START.plusDays(2), 45, 5, "遇到配置问题", null));
        var item = postponed.tasks().stream().filter(task -> task.id().equals(Long.toString(first))).findFirst().orElseThrow();
        assertThat(item.task().estimatedMinutes()).isEqualTo(45);
        assertThat(item.history().getFirst().previousDueDate()).isEqualTo(START);
        assertThat(item.history().getFirst().previousEstimatedMinutes()).isEqualTo(30);
        plans.changeTask(id, first, new StudyPlanChange.Task(3, StudyTaskStatus.COMPLETED,
                null, null, 40, "已完成模拟", "可以进入下一节"));
        var finished = plans.changeTask(id, second, new StudyPlanChange.Task(4, StudyTaskStatus.SKIPPED,
                null, null, null, null, null));

        assertThat(finished.progress()).isEqualTo(new StudyPlanView.Progress(2, 1, 1, 0, 45));
        mvc.perform(get(PATH + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.plan.title").value("修改后"))
                .andExpect(jsonPath("$.data.plan.version").value(5))
                .andExpect(jsonPath("$.data.tasks[1].history[1].feedback").value("可以进入下一节"));
    }

    @Test
    void rejectsStaleConfirmationAndTasksBeforeConfirmation() throws Exception {
        var draft = plans.create(draft("并发测试"));
        long id = Long.parseLong(draft.plan().id());
        mvc.perform(post(PATH + "/" + id + "/items/" + draft.tasks().getFirst().id() + "/records")
                        .contentType("application/json").content("""
                                {"version":0,"status":"COMPLETED","actualMinutes":30}
                                """))
                .andExpect(status().isConflict());
        plans.edit(id, new StudyPlanChange.Edit(0, draft("新版")));
        mvc.perform(post(PATH + "/" + id + "/confirm").contentType("application/json").content("""
                        {"version":0}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900));
        assertThat(plans.get(id).plan().status()).isEqualTo(StudyPlanStatus.DRAFT);
        assertThat(plans.get(id).plan().version()).isOne();
    }

    private long planCount() {
        return jdbc.queryForObject("SELECT count(*) FROM study_plans", Long.class);
    }

    private static StudyPlanDraft draft(String title) {
        return new StudyPlanDraft(GOAL, new StudyPlanDraft.Outline(title, List.of(
                new StudyPlanDraft.Task("基础", "调用 ChatClient", START, 30, "返回测试回复"),
                new StudyPlanDraft.Task("实践", "接入流式输出", START.plusDays(1), 30, "显示流式内容"))));
    }

    private static ChatResponse modelReply(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }
}
