package com.ym.yanaiagent.knowledge.support;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileValidator;
import com.ym.yanaiagent.service.knowledge.support.ValidatedKnowledgeFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KnowledgeFileValidatorTest {

    @TempDir
    private Path temporaryDirectory;

    @Test
    void acceptsUtf8MarkdownAndReturnsCanonicalMetadata() throws Exception {
        var file = new MockMultipartFile(
                "file", "../notes.md", "application/octet-stream", "# 向量检索".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> validator().validate(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件名格式无效");

        var safeFile = new MockMultipartFile(
                "file", "notes.md", "application/octet-stream", "# 向量检索".getBytes(StandardCharsets.UTF_8));
        ValidatedKnowledgeFile validated = validator().validate(safeFile);

        assertThat(validated.sourceName()).isEqualTo("notes.md");
        assertThat(validated.title()).isEqualTo("notes");
        assertThat(validated.contentType()).isEqualTo("text/markdown");
        assertThat(validated.extension()).isEqualTo("md");
        assertThat(validated.bytes()).isEqualTo(safeFile.getBytes());
    }

    @Test
    void rejectsUnsupportedMimeSpoofedPdfAndMalformedText() {
        var wrongMime = new MockMultipartFile("file", "notes.md", "image/png", "hello".getBytes());
        var spoofedPdf = new MockMultipartFile("file", "notes.pdf", "application/pdf", "not a pdf".getBytes());
        var binaryText = new MockMultipartFile("file", "notes.txt", "text/plain",
                new byte[] {(byte) 0xC3, (byte) 0x28});

        assertThatThrownBy(() -> validator().validate(wrongMime))
                .isInstanceOf(BusinessException.class).hasMessageContaining("文件类型");
        assertThatThrownBy(() -> validator().validate(spoofedPdf))
                .isInstanceOf(BusinessException.class).hasMessageContaining("PDF 文件头");
        assertThatThrownBy(() -> validator().validate(binaryText))
                .isInstanceOf(BusinessException.class).hasMessageContaining("UTF-8");
    }

    private KnowledgeFileValidator validator() {
        return new KnowledgeFileValidator(new KnowledgeProperties(
                temporaryDirectory, DataSize.ofMegabytes(1), 800, 120, 100, 20, 500, 5, 0.3));
    }
}
