package com.example.tomatomall.service;

import java.io.InputStream;

/**
 * 统一对象存储服务接口
 * 支持阿里云 OSS、华为云 OBS 等多种实现
 * 通过 application.yml 中的 storage.type 配置项切换实现
 */
public interface StorageService {

    /**
     * 上传文件到对象存储
     *
     * @param objectName  对象名称（文件在存储桶中的路径/名称）
     * @param inputStream 文件输入流
     * @return 文件的可访问 URL
     */
    String upload(String objectName, InputStream inputStream);
}