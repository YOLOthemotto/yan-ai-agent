package com.ym.yanaiagent.service.knowledge.support;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * 在文件落盘前校验上传名称、MIME、大小和内容签名。
 */
@Component
@Profile("session-postgres")
public class KnowledgeFileValidator {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("pdf", "md", "markdown", "txt");
    private static final Set<String> TEXT_CONTENT_TYPES =
            Set.of("text/plain", "text/markdown", "application/octet-stream");

    private final long maxFileSize;

    /**
     * 使用服务端大小配置创建校验器。
     *
     * @param properties 知识库配置
     */
    public KnowledgeFileValidator(KnowledgeProperties properties) {
        this.maxFileSize = properties.maxFileSize().toBytes();
    }

    /**
     * 校验并读取上传文件。
     *
     * @param file multipart 上传文件
     * @return 规范化名称、类型和内容
     */
    public ValidatedKnowledgeFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw invalid("上传文件不能为空");
        }
        if (file.getSize() > maxFileSize) {
            throw invalid("文件大小超过 " + maxFileSize / (1024 * 1024) + " MB 限制");
        }

        String sourceName = file.getOriginalFilename();
        if (!StringUtils.hasText(sourceName)
                || sourceName.length() > 255
                || sourceName.contains("/")
                || sourceName.contains("\\")
                || sourceName.chars().anyMatch(character -> Character.isISOControl(character))) {
            throw invalid("文件名格式无效");
        }

        int extensionStart = sourceName.lastIndexOf('.');
        if (extensionStart <= 0) {
            throw invalid("仅支持 PDF、Markdown 和 TXT 文件");
        }
        String extension = sourceName.substring(extensionStart + 1).toLowerCase(Locale.ROOT);
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw invalid("仅支持 PDF、Markdown 和 TXT 文件");
        }

        String contentType = normalizeContentType(file.getContentType());
        validateContentType(extension, contentType);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无法读取上传文件");
        }
        validateSignature(extension, bytes);

        String baseName = sourceName.substring(0, extensionStart).trim();
        String title = StringUtils.hasText(baseName) ? baseName : "未命名文档";
        if (title.length() > 200) {
            title = title.substring(0, 200);
        }
        return new ValidatedKnowledgeFile(sourceName, title, canonicalContentType(extension, contentType),
                extension, bytes);
    }

    private static void validateContentType(String extension, String contentType) {
        if (contentType.isBlank()) {
            return;
        }
        boolean supported = "pdf".equals(extension)
                ? "application/pdf".equals(contentType)
                : TEXT_CONTENT_TYPES.contains(contentType);
        if (!supported) {
            throw invalid("文件类型与扩展名不匹配");
        }
    }

    private static void validateSignature(String extension, byte[] bytes) {
        if ("pdf".equals(extension)) {
            if (bytes.length < 5
                    || bytes[0] != '%'
                    || bytes[1] != 'P'
                    || bytes[2] != 'D'
                    || bytes[3] != 'F'
                    || bytes[4] != '-') {
                throw invalid("PDF 文件头无效");
            }
            return;
        }

        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
        } catch (CharacterCodingException exception) {
            throw invalid("Markdown 和 TXT 必须使用 UTF-8 编码");
        }
        for (byte value : bytes) {
            if (value == 0) {
                throw invalid("文本文件包含无效二进制内容");
            }
        }
    }

    private static String normalizeContentType(String contentType) {
        if (!StringUtils.hasText(contentType)) {
            return "";
        }
        int parameterStart = contentType.indexOf(';');
        String normalized = (parameterStart < 0 ? contentType : contentType.substring(0, parameterStart))
                .trim().toLowerCase(Locale.ROOT);
        return normalized;
    }

    private static String canonicalContentType(String extension, String contentType) {
        if (contentType.isBlank() || "application/octet-stream".equals(contentType)) {
            return "pdf".equals(extension) ? "application/pdf"
                    : "txt".equals(extension) ? "text/plain" : "text/markdown";
        }
        return contentType;
    }

    private static BusinessException invalid(String detail) {
        return new BusinessException(ErrorCode.PARAMS_ERROR, detail);
    }
}
