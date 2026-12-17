package com.ym.yanaiagent.service.knowledge.support;

import com.ym.yanaiagent.config.knowledge.KnowledgeProperties;
import com.ym.yanaiagent.exception.BusinessException;
import com.ym.yanaiagent.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 将上传文件限制在应用配置的根目录中。
 */
@Slf4j
@Component
@Profile("session-postgres")
public class KnowledgeFileStorage {

    private final Path root;

    /**
     * 创建并验证知识库文件根目录。
     *
     * @param properties 知识库配置
     */
    public KnowledgeFileStorage(KnowledgeProperties properties) {
        try {
            Files.createDirectories(properties.storageDirectory());
            this.root = properties.storageDirectory().toAbsolutePath().normalize().toRealPath();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot initialize knowledge storage directory", exception);
        }
    }

    /**
     * 使用内部 ID 生成存储路径并写入文件。
     *
     * @param knowledgeBaseId 知识库 ID
     * @param documentId 文档 ID
     * @param extension 已校验的扩展名
     * @param bytes 文件内容
     * @return 根目录内的相对存储路径
     */
    public String save(long knowledgeBaseId, long documentId, String extension, byte[] bytes) {
        Path relative = Path.of(Long.toString(knowledgeBaseId))
                .resolve(documentId + "." + extension)
                .normalize();
        Path directory = resolve(relative).getParent();
        try {
            Files.createDirectories(directory);
            if (Files.isSymbolicLink(directory)) {
                throw new IOException("Knowledge storage directory must not be a symbolic link");
            }
            Files.write(resolve(relative), bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return relative.toString();
        } catch (IOException exception) {
            log.warn("Failed to save knowledge document: knowledgeBaseId={}, documentId={}, exceptionType={}",
                    knowledgeBaseId, documentId, exception.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "保存上传文件失败");
        }
    }

    /**
     * 删除数据库中记录的相对路径对应文件。
     *
     * @param relativePath 相对存储路径
     */
    public void delete(String relativePath) {
        if (relativePath == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException exception) {
            log.warn("Failed to delete knowledge document file: path={}, exceptionType={}",
                    relativePath, exception.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "删除上传文件失败");
        }
    }

    private Path resolve(Path relative) {
        if (relative.isAbsolute() || relative.startsWith("..")) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "文档存储路径越界");
        }
        Path resolved = root.resolve(relative).normalize();
        if (!resolved.startsWith(root)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "文档存储路径越界");
        }
        return resolved;
    }

    private Path resolve(String relativePath) {
        try {
            return resolve(Path.of(relativePath));
        } catch (RuntimeException exception) {
            if (exception instanceof BusinessException) {
                throw exception;
            }
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无效的文档存储路径");
        }
    }
}
