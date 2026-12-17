package com.ym.yanaiagent.controller.knowledge;

import com.ym.yanaiagent.common.BaseResponse;
import com.ym.yanaiagent.common.ResultUtils;
import com.ym.yanaiagent.service.knowledge.service.KnowledgeService;
import com.ym.yanaiagent.service.knowledge.model.dto.CreateKnowledgeBaseRequest;
import com.ym.yanaiagent.service.knowledge.model.dto.KnowledgeSearchRequest;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeBase;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeDocument;
import com.ym.yanaiagent.service.knowledge.model.vo.KnowledgeSearchResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 个人知识库文档管理和语义检索接口。
 */
@Tag(name = "个人知识库", description = "创建知识库、上传资料、检索和删除文档")
@Profile("session-postgres")
@RestController
@RequestMapping("/v1/knowledge-bases")
public class KnowledgeController {

    private final KnowledgeService knowledge;

    /**
     * 创建知识库接口。
     *
     * @param knowledge 知识库服务
     */
    public KnowledgeController(KnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    @Operation(summary = "创建知识库")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BaseResponse<KnowledgeBase> create(@Valid @RequestBody CreateKnowledgeBaseRequest request) {
        return ResultUtils.success(knowledge.create(request));
    }

    @Operation(summary = "列出知识库")
    @GetMapping
    public BaseResponse<List<KnowledgeBase>> list() {
        return ResultUtils.success(knowledge.list());
    }

    @Operation(summary = "列出知识库文档")
    @GetMapping("/{knowledgeBaseId}/documents")
    public BaseResponse<List<KnowledgeDocument>> documents(@PathVariable Long knowledgeBaseId) {
        return ResultUtils.success(knowledge.documents(knowledgeBaseId));
    }

    @Operation(summary = "上传并处理 PDF、Markdown 或 TXT 文档")
    @PostMapping(path = "/{knowledgeBaseId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public BaseResponse<KnowledgeDocument> upload(
            @PathVariable Long knowledgeBaseId,
            @RequestPart("file") MultipartFile file) {
        return ResultUtils.success(knowledge.upload(knowledgeBaseId, file));
    }

    @Operation(summary = "删除文档及其文件、元数据和向量")
    @DeleteMapping("/{knowledgeBaseId}/documents/{documentId}")
    public BaseResponse<Void> delete(
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long documentId) {
        knowledge.deleteDocument(knowledgeBaseId, documentId);
        return ResultUtils.success(null);
    }

    @Operation(summary = "在知识库内执行语义检索")
    @PostMapping("/{knowledgeBaseId}/search")
    public BaseResponse<KnowledgeSearchResult> search(
            @PathVariable Long knowledgeBaseId,
            @Valid @RequestBody KnowledgeSearchRequest request) {
        return ResultUtils.success(knowledge.search(knowledgeBaseId, request));
    }
}
