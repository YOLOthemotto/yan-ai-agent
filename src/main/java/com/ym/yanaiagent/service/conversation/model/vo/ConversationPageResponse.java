package com.ym.yanaiagent.service.conversation.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 会话分页查询结果。
 *
 * @param items    当前页会话列表
 * @param offset   当前页起始偏移量
 * @param limit    请求的每页最大条数
 * @param hasMore  是否还有后续数据
 */
@Schema(description = "会话列表分页结果")
public record ConversationPageResponse(
        @Schema(description = "当前页会话") List<ConversationResponse> items,
        @Schema(description = "起始偏移量", example = "0") int offset,
        @Schema(description = "每页条数", example = "30") int limit,
        @Schema(description = "是否存在下一页", example = "false") boolean hasMore) {
}
