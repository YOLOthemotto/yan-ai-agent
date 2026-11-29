package com.ym.yanaiagent.tools;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.support.ToolCallbacks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileOperationToolTest {

    @TempDir
    Path tempDirectory;

    private Path rootDirectory;
    private FileOperationTool tool;

    @BeforeEach
    void setUp() throws IOException {
        // macOS 的临时目录可能经过 /var 符号链接，先解析成真实路径。
        rootDirectory = tempDirectory.toRealPath().resolve("tmp/file");
        tool = new FileOperationTool(rootDirectory);
    }

    @Test
    void createsParentDirectoriesAndOverwritesUtf8Text() throws IOException {
        tool.writeFile("notes/demo.txt", "你好，Spring AI！");
        assertThat(Files.readString(rootDirectory.resolve("notes/demo.txt")))
                .isEqualTo("你好，Spring AI！");
        assertThat(tool.readFile("notes/demo.txt")).isEqualTo("你好，Spring AI！");

        tool.writeFile("notes/demo.txt", "新的内容");
        assertThat(tool.readFile("notes/demo.txt")).isEqualTo("新的内容");

        tool.writeFile("notes/demo.txt", "");
        assertThat(tool.readFile("notes/demo.txt")).isEmpty();
    }

    @Test
    void writesFileInProjectDirectory() {
        // 无参构造使用 FILE_ROOT，即项目根目录下的 tmp/file。
        FileOperationTool fileTool = new FileOperationTool();

        String result = fileTool.writeFile(
                "tool-demo.txt", "你好，这是我的第一个 Spring AI 工具！");

        String content = fileTool.readFile("tool-demo.txt");

        System.out.println("文件目录：" + FileOperationTool.FILE_ROOT);
        System.out.println("写入结果：" + result);
        System.out.println("读取内容：" + content);

        assertThat(content).isEqualTo("你好，这是我的第一个 Spring AI 工具！");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", ".", "../outside.txt", "../file-other/outside.txt", "notes/../../outside.txt"})
    void rejectsEmptyAndEscapingPaths(String filePath) {
        assertThatThrownBy(() -> tool.readFile(filePath)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tool.writeFile(filePath, "content")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAbsolutePathsAndNullContent() {
        String absolutePath = rootDirectory.resolve("demo.txt").toString();
        assertThatThrownBy(() -> tool.readFile(absolutePath)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tool.writeFile(absolutePath, "content")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tool.writeFile("demo.txt", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reportsMissingFilesAndDirectories() throws IOException {
        assertThatThrownBy(() -> tool.readFile("missing.txt"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("文件不存在");
        Files.createDirectories(rootDirectory.resolve("notes"));
        assertThatThrownBy(() -> tool.readFile("notes"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("不是普通文件");
    }

    @Test
    void rejectsSymbolicLinksToFilesAndDirectories() throws IOException {
        Path outside = Files.createDirectory(tempDirectory.toRealPath().resolve("outside"));
        Path outsideFile = Files.writeString(outside.resolve("demo.txt"), "不能被覆盖");
        Files.createDirectories(rootDirectory);
        Files.createSymbolicLink(rootDirectory.resolve("linked.txt"), outsideFile);
        Files.createSymbolicLink(rootDirectory.resolve("linked-directory"), outside);

        for (String filePath : new String[]{"linked.txt", "linked-directory/demo.txt", "linked-directory/new.txt"}) {
            assertThatThrownBy(() -> tool.readFile(filePath))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("符号链接");
            assertThatThrownBy(() -> tool.writeFile(filePath, "content"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("符号链接");
        }
        assertThat(Files.readString(outsideFile)).isEqualTo("不能被覆盖");
        assertThat(outside.resolve("new.txt")).doesNotExist();
    }

    @Test
    void rejectsSymbolicLinksInRootDirectory() throws IOException {
        Path outside = Files.createDirectory(tempDirectory.toRealPath().resolve("outside"));
        Files.createSymbolicLink(rootDirectory.getParent(), outside);

        assertThatThrownBy(() -> tool.writeFile("demo.txt", "content"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("符号链接");
        assertThat(outside.resolve("file/demo.txt")).doesNotExist();
    }

    @Test
    void springAiCanDiscoverAndInvokeTools() {
        var callbacks = ToolCallbacks.from(tool);
        var write = Arrays.stream(callbacks)
                .filter(callback -> callback.getToolDefinition().name().equals("writeFile"))
                .findFirst().orElseThrow();
        var read = Arrays.stream(callbacks)
                .filter(callback -> callback.getToolDefinition().name().equals("readFile"))
                .findFirst().orElseThrow();

        write.call("""
                {"filePath":"demo.txt","content":"通过 Spring AI 调用"}
                """);
        assertThat(read.call("""
                {"filePath":"demo.txt"}
                """)).contains("通过 Spring AI 调用");
    }
}
