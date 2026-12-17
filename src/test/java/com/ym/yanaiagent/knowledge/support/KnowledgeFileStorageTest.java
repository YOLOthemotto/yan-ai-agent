package com.ym.yanaiagent.knowledge.support;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.service.knowledge.support.KnowledgeFileStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KnowledgeFileStorageTest {

    @TempDir
    private Path temporaryDirectory;

    @Test
    void savesAndDeletesOnlyWithinConfiguredStorageRoot() throws Exception {
        var storage = storage();
        String relativePath = storage.save(42, 1001, "txt", "hello".getBytes());

        assertThat(relativePath).isEqualTo(Path.of("42", "1001.txt").toString());
        assertThat(Files.readString(temporaryDirectory.resolve(relativePath))).isEqualTo("hello");

        storage.delete(relativePath);
        assertThat(temporaryDirectory.resolve(relativePath)).doesNotExist();
    }

    @Test
    void rejectsPathsEscapingStorageRoot() {
        assertThatThrownBy(() -> storage().delete("../outside.txt"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("越界");
    }

    private KnowledgeFileStorage storage() {
        return new KnowledgeFileStorage(new KnowledgeProperties(
                temporaryDirectory, DataSize.ofMegabytes(1), 800, 120, 100, 20, 500, 5, 0.3));
    }
}
