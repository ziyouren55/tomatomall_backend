package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.service.StorageService;
import com.obs.services.ObsClient;
import com.obs.services.model.PutObjectRequest;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;

import java.io.InputStream;

/**
 * 华为云 OBS 存储实现
 * 当 storage.type=obs 时激活
 */
@Getter
@Setter
@Service
@ConfigurationProperties(prefix = "huawei.obs")
@ConditionalOnProperty(name = "storage.type", havingValue = "obs")
public class HuaweiObsStorageService implements StorageService {

    private String endpoint;
    private String ak;
    private String sk;
    private String bucket;

    @Override
    public String upload(String objectName, InputStream inputStream) {
        ObsClient obsClient = new ObsClient(ak, sk, endpoint);
        try {
            PutObjectRequest putObjectRequest = new PutObjectRequest(bucket, objectName, inputStream);
            obsClient.putObject(putObjectRequest);

            // 拼接华为云 OBS 公共访问 URL
            // 格式: https://{bucket}.{endpoint去掉https://}/{objectName}
            String domain = endpoint.replace("https://", "").replace("http://", "");
            return "https://" + bucket + "." + domain + "/" + objectName;
        } catch (Exception e) {
            throw new RuntimeException("华为云 OBS 文件上传失败", e);
        } finally {
            try {
                obsClient.close();
            } catch (Exception e) {
                // ignore close exception
            }
        }
    }
}