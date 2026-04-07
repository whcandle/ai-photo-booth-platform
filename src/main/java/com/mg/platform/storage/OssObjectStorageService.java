package com.mg.platform.storage;

import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.OSSObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.Date;

/**
 * 阿里云 OSS：按 key 读取对象、生成 GET 预签名 URL。
 */
@Service
@ConditionalOnProperty(name = "object-storage.type", havingValue = "oss")
public class OssObjectStorageService implements ObjectStorageService {

  private final String endpoint;
  private final String bucketName;
  private final String accessKeyId;
  private final String accessKeySecret;

  public OssObjectStorageService(
      @Value("${oss.endpoint}") String endpoint,
      @Value("${oss.bucket-name}") String bucketName,
      @Value("${oss.access-key-id}") String accessKeyId,
      @Value("${oss.access-key-secret}") String accessKeySecret) {
    this.endpoint = endpoint;
    this.bucketName = bucketName;
    this.accessKeyId = accessKeyId;
    this.accessKeySecret = accessKeySecret;
  }

  private OSS buildClient() {
    if (!StringUtils.hasText(accessKeyId) || !StringUtils.hasText(accessKeySecret)) {
      throw new ObjectStorageException(
          "OSS credentials missing: set oss.access-key-id / oss.access-key-secret (e.g. OSS_ACCESS_KEY_ID / OSS_ACCESS_KEY_SECRET)");
    }
    return new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
  }

  private static String normalizeKey(String objectKey) {
    if (objectKey == null) {
      return "";
    }
    String k = objectKey.trim();
    while (k.startsWith("/")) {
      k = k.substring(1);
    }
    return k;
  }

  @Override
  public byte[] getObject(String objectKey) {
    String key = normalizeKey(objectKey);
    if (!StringUtils.hasText(key)) {
      throw new ObjectStorageException("objectKey is blank");
    }
    OSS client = buildClient();
    try {
      if (!client.doesObjectExist(bucketName, key)) {
        throw new ObjectStorageException("Object not found: " + key);
      }
      try (OSSObject ossObject = client.getObject(bucketName, key);
          InputStream in = ossObject.getObjectContent()) {
        return in.readAllBytes();
      }
    } catch (IOException e) {
      throw new ObjectStorageException("Failed to read object: " + key, e);
    } finally {
      client.shutdown();
    }
  }

  @Override
  public String signGetUrl(String objectKey, Duration ttl) {
    String key = normalizeKey(objectKey);
    if (!StringUtils.hasText(key)) {
      throw new ObjectStorageException("objectKey is blank");
    }
    if (ttl == null || ttl.isNegative() || ttl.isZero()) {
      throw new ObjectStorageException("ttl must be positive");
    }
    OSS client = buildClient();
    try {
      Date expiration = new Date(System.currentTimeMillis() + ttl.toMillis());
      GeneratePresignedUrlRequest request =
          new GeneratePresignedUrlRequest(bucketName, key, HttpMethod.GET);
      request.setExpiration(expiration);
      URL signed = client.generatePresignedUrl(request);
      return signed.toString();
    } finally {
      client.shutdown();
    }
  }

  @Override
  public void putObject(String objectKey, byte[] data, String contentType) {
    String key = normalizeKey(objectKey);
    if (!StringUtils.hasText(key)) {
      throw new ObjectStorageException("objectKey is blank");
    }
    if (data == null) {
      throw new ObjectStorageException("data is null");
    }
    OSS client = buildClient();
    try {
      ObjectMetadata meta = new ObjectMetadata();
      meta.setContentLength(data.length);
      if (StringUtils.hasText(contentType)) {
        meta.setContentType(contentType);
      }
      client.putObject(bucketName, key, new ByteArrayInputStream(data), meta);
    } finally {
      client.shutdown();
    }
  }
}
