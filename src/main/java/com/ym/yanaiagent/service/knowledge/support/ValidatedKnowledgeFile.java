package com.ym.yanaiagent.service.knowledge.support;

/**
 * 已通过扩展名、MIME、大小和文件签名校验的上传内容。
 *
 * @param sourceName 只包含文件名的原始名称
 * @param title 去掉扩展名后的显示标题
 * @param contentType 规范化 MIME
 * @param extension 小写文件扩展名
 * @param bytes 原始文件内容
 */
public record ValidatedKnowledgeFile(
        String sourceName,
        String title,
        String contentType,
        String extension,
        byte[] bytes) {
}
