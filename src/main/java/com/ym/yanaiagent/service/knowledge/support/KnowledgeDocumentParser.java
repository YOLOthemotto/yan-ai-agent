package com.ym.yanaiagent.service.knowledge.support;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 使用 Spring AI DocumentReader 和 TextSplitter 解析、切分上传资料。
 */
@Component
@Profile("session-postgres")
public class KnowledgeDocumentParser {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile(
            "(?m)^\\s{0,3}#{1,6}\\s+(.+?)\\s*#*\\s*$");

    private final TokenTextSplitter splitter;
    private final int maxChunksPerDocument;

    /**
     * 根据服务端配置创建解析器。
     *
     * @param properties 知识库切片配置
     */
    public KnowledgeDocumentParser(KnowledgeProperties properties) {
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(properties.chunkSizeTokens())
                .withChunkOverlap(properties.chunkOverlapTokens())
                .withMinChunkSizeChars(properties.minChunkSizeChars())
                .withMinChunkLengthToEmbed(properties.minChunkLengthToEmbed())
                .withMaxNumChunks(properties.maxChunksPerDocument())
                .build();
        this.maxChunksPerDocument = properties.maxChunksPerDocument();
    }

    /**
     * 解析文件并为业务切片和 pgvector 文档分别生成 ID。
     *
     * @param knowledgeBaseId 所属知识库 ID
     * @param documentId 业务文档 ID
     * @param file 已通过校验的上传文件
     * @return 带元数据的可写入切片
     */
    public List<ParsedKnowledgeChunk> parse(long knowledgeBaseId, long documentId,
                                            ValidatedKnowledgeFile file) {
        List<Document> parsed = "pdf".equals(file.extension())
                ? readPdf(file)
                : readText(file);
        List<Document> splitDocuments = splitter.apply(sanitizeExtractedDocuments(parsed)).stream()
                .filter(document -> StringUtils.hasText(document.getText()))
                .toList();
        if (splitDocuments.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文档没有提取到可检索文本");
        }
        if (splitDocuments.size() > maxChunksPerDocument) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "文档切片数量超过 " + maxChunksPerDocument + " 的限制");
        }

        List<ParsedKnowledgeChunk> chunks = new ArrayList<>(splitDocuments.size());
        String currentSectionTitle = file.title();
        for (int index = 0; index < splitDocuments.size(); index++) {
            Document split = splitDocuments.get(index);
            Long chunkId = IdWorker.getId();
            String vectorId = UUID.randomUUID().toString();
            Integer pageNumber = pageNumber(split.getMetadata());
            currentSectionTitle = markdownHeading(file.extension(), split.getText())
                    .orElse(currentSectionTitle);
            String sectionTitle = bounded(currentSectionTitle, 300);
            Map<String, Object> metadata = new HashMap<>(split.getMetadata());
            metadata.put("knowledge_base_id", Long.toString(knowledgeBaseId));
            metadata.put("document_id", Long.toString(documentId));
            metadata.put("chunk_id", chunkId.toString());
            metadata.put("source_name", file.sourceName());
            metadata.put("title", file.title());
            metadata.put("page_number", pageNumber);
            metadata.put("section_title", sectionTitle);
            metadata.put("chunk_index", index);
            metadata.put("content_type", file.contentType());
            metadata.values().removeIf(Objects::isNull);

            chunks.add(new ParsedKnowledgeChunk(
                    chunkId,
                    index,
                    pageNumber,
                    sectionTitle,
                    split.getText(),
                    new Document(vectorId, split.getText(), metadata)));
        }
        return List.copyOf(chunks);
    }

    private static List<Document> readPdf(ValidatedKnowledgeFile file) {
        var config = PdfDocumentReaderConfig.builder()
                .withPagesPerDocument(1)
                .build();
        return new PagePdfDocumentReader(resource(file), config).get();
    }

    private static List<Document> readText(ValidatedKnowledgeFile file) {
        TextReader reader = new TextReader(resource(file));
        reader.getCustomMetadata().put("source_name", file.sourceName());
        return reader.get();
    }

    private static List<Document> sanitizeExtractedDocuments(List<Document> documents) {
        return documents.stream()
                .map(document -> {
                    String text = document.getText();
                    if (text == null || text.indexOf('\0') < 0) {
                        return document;
                    }
                    return document.mutate().text(text.replace("\0", "")).build();
                })
                .toList();
    }

    private static ByteArrayResource resource(ValidatedKnowledgeFile file) {
        return new ByteArrayResource(file.bytes(), file.sourceName()) {
            @Override
            public String getFilename() {
                return file.sourceName();
            }
        };
    }

    private static Integer pageNumber(Map<String, Object> metadata) {
        Object value = metadata.get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Optional<String> markdownHeading(String extension, String content) {
        if ("md".equals(extension) || "markdown".equals(extension)) {
            var heading = MARKDOWN_HEADING.matcher(content);
            if (heading.find()) {
                return Optional.of(heading.group(1).trim());
            }
        }
        return Optional.empty();
    }

    private static String bounded(String value, int maximumLength) {
        return value.length() <= maximumLength ? value : value.substring(0, maximumLength);
    }
}
