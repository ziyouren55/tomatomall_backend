package com.example.tomatomall.service.serviceImpl;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.PutObjectRequest;
import com.example.tomatomall.service.StorageService;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.Date;

/**
 * 阿里云 OSS 存储实现
 * 当 storage.type=oss 时激活
 */
@Getter
@Setter
@Service
@ConfigurationProperties(prefix = "aliyun.oss")
@ConditionalOnProperty(name = "storage.type", havingValue = "oss")
public class AliyunOssStorageService implements StorageService {

    private String endpoint;
    private String accessKeyId;
    private String accessKeySecret;
    private String bucketName;

    @Override
    public String upload(String objectName, InputStream inputStream) {
        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try {
            PutObjectRequest putObjectRequest = new PutObjectRequest(bucketName, objectName, inputStream);
            ossClient.putObject(putObjectRequest);

            // 生成带签名的URL，截取掉签名参数，获取外链
            return ossClient.generatePresignedUrl(bucketName, objectName,
                            new Date(System.currentTimeMillis() + 3600L * 1000))
                    .toString()
                    .split("\\?Expires")[0];
        } finally {
            ossClient.shutdown();
        }
    }
}