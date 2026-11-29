package com.ym.yanaiagent.tools;

import cn.hutool.core.io.FileUtil;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 限定目录内的文本文件读写工具，使用 Hutool 统一按 UTF-8 操作。
 * <p>通过 ChatClient 的 {@code .tools(fileOperationTool)} 注册后，模型才能调用；
 * {@code @Component} 只负责将工具交给 Spring 管理。
 */
@Component
public class FileOperationTool {

    /**
     * 所有文件操作的根目录；请从项目根目录启动应用，user.dir 即启动时的工作目录。
     */
    public static final Path FILE_ROOT = Path.of(System.getProperty("user.dir"), "tmp", "file")
            .toAbsolutePath().normalize();

    private final Path rootDirectory;

    /**
     * Spring 创建工具时，固定使用项目根目录下的 tmp/file。
     */
    public FileOperationTool() {
        this(FILE_ROOT);
    }

    // 同包测试可以使用独立临时目录，避免读写项目中的真实文件。
    FileOperationTool(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    /**
     * 读取完整文本，文件不存在或读取失败时抛出异常。
     *
     * @param filePath 相对于 tmp/file 的文件路径
     * @return UTF-8 文本内容
     */
    @Tool(description = "读取 tmp/file 目录内的 UTF-8 文本文件，返回完整内容")
    public String readFile(
            @ToolParam(description = "相对于 tmp/file 的文件路径，例如 notes/demo.txt；不能使用绝对路径或越界路径")
            String filePath) {
        Path file = resolveFile(filePath);
        Assert.isTrue(Files.isRegularFile(file), "文件不存在或不是普通文件：" + filePath);
        return FileUtil.readUtf8String(file.toFile());
    }

    /**
     * 覆盖写入文本；Hutool 会自动创建缺失的父目录和文件。
     *
     * @param filePath 相对于 tmp/file 的文件路径
     * @param content 待写入的文本，允许空字符串
     * @return 写入成功提示
     */
    @Tool(description = "将文本以 UTF-8 写入 tmp/file 目录内的文件；自动创建父目录和文件，已有文件将被覆盖")
    public String writeFile(
            @ToolParam(description = "相对于 tmp/file 的文件路径，例如 notes/demo.txt；不能使用绝对路径或越界路径")
            String filePath,
            @ToolParam(description = "待写入的完整文本内容，空字符串表示清空文件")
            String content) {
        Assert.notNull(content, "文件内容不能为 null");
        Path file = resolveFile(filePath);
        FileUtil.writeUtf8String(content, file.toFile());
        return "文件写入成功：" + rootDirectory.relativize(file);
    }

    private Path resolveFile(String filePath) {
        Assert.hasText(filePath, "文件路径不能为空");
        Path relativePath = Path.of(filePath);
        Assert.isTrue(!relativePath.isAbsolute(), "只能使用相对于 tmp/file 的文件路径");

        // normalize 消除 .. 等路径片段，再按路径组件判断，防止访问 tmp/file 以外的位置。
        Path file = rootDirectory.resolve(relativePath).normalize();
        Assert.isTrue(file.startsWith(rootDirectory) && !file.equals(rootDirectory),
                "文件路径必须位于 tmp/file 目录内");

        // 单纯的 startsWith 无法防住符号链接；同时检查文件和各级父目录，避免链接指向目录外。
        for (Path current = file; current != null; current = current.getParent()) {
            Assert.isTrue(!Files.isSymbolicLink(current), "文件路径不能包含符号链接");
        }
        return file;
    }
}
