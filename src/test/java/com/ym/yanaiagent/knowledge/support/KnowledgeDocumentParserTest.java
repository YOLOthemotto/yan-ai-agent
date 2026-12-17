package com.ym.yanaiagent.knowledge.support;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeDocumentParser;
import com.ym.yanaiagent.service.knowledge.support.ParsedKnowledgeChunk;
import com.ym.yanaiagent.service.knowledge.support.ValidatedKnowledgeFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeDocumentParserTest {

    @Test
    void removesNulCharactersFromExtractedTextBeforeSplitting() {
        String extractedText = "# RAG-WIND-7742" + (char) 0 + "\n\n"
                + "业务切片使用" + (char) 0 + "雪花 ID。";
        var file = new ValidatedKnowledgeFile(
                "nul.txt", "nul", "text/plain", "txt",
                extractedText.getBytes(StandardCharsets.UTF_8));

        List<ParsedKnowledgeChunk> chunks = parser().parse(42, 1001, file);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.content()).doesNotContain("\0");
            assertThat(chunk.document().getText()).doesNotContain("\0");
        });
        assertThat(chunks).extracting(ParsedKnowledgeChunk::content)
                .anySatisfy(content -> assertThat(content).contains("RAG-WIND-7742", "雪花 ID"));
    }

    @Test
    void splitsMarkdownAndAddsStableTraceabilityMetadata() {
        String content = """
                # Spring AI RAG

                Advisors add cross-cutting behavior to a ChatClient request.
                Retrieval adds documents that came from the selected knowledge base.
                """;
        var file = new ValidatedKnowledgeFile(
                "spring-ai.md", "spring-ai", "text/markdown", "md",
                content.getBytes(StandardCharsets.UTF_8));

        List<ParsedKnowledgeChunk> chunks = parser().parse(42, 1001, file);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.id()).isGreaterThan(9_007_199_254_740_991L);
            assertThat(chunk.sectionTitle()).isEqualTo("Spring AI RAG");
            assertThat(UUID.fromString(chunk.document().getId())).isNotNull();
            assertThat(chunk.document().getId()).isNotEqualTo(chunk.id().toString());
            assertThat(chunk.document().getMetadata())
                    .containsEntry("knowledge_base_id", "42")
                    .containsEntry("document_id", "1001")
                    .containsEntry("chunk_id", chunk.id().toString())
                    .containsEntry("source_name", "spring-ai.md")
                    .containsEntry("chunk_index", chunk.chunkIndex());
        });
    }

    @Test
    void readsPdfTextWithRealPageNumber() throws Exception {
        byte[] bytes;
        try (var pdf = new PDDocument(); var output = new ByteArrayOutputStream()) {
            var page = new PDPage();
            pdf.addPage(page);
            try (var stream = new PDPageContentStream(pdf, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(72, 720);
                stream.showText("Spring AI retrieval augmented generation");
                stream.endText();
            }
            pdf.save(output);
            bytes = output.toByteArray();
        }
        var file = new ValidatedKnowledgeFile("guide.pdf", "guide", "application/pdf", "pdf", bytes);

        List<ParsedKnowledgeChunk> chunks = parser().parse(7, 11, file);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.pageNumber()).isPositive();
            assertThat(chunk.document().getText()).containsIgnoringCase("retrieval");
            assertThat(chunk.document().getMetadata()).containsEntry("page_number", chunk.pageNumber());
        });
    }

    private static KnowledgeDocumentParser parser() {
        return new KnowledgeDocumentParser(new KnowledgeProperties(
                Path.of("data"), DataSize.ofMegabytes(1), 30, 5, 1, 1, 100, 5, 0.3));
    }
}
