package com.mg.platform.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 未启用 OSS 时的占位实现（避免误用在生产：调用即抛出明确异常）。
 */
@Service
@ConditionalOnProperty(name = "object-storage.type", havingValue = "none", matchIfMissing = true)
public class NoOpObjectStorageService implements ObjectStorageService {

  private static final String HINT =
      "Object storage is disabled (object-storage.type=none). Set object-storage.type=oss and OSS_* env vars to enable.";

  @Override
  public byte[] getObject(String objectKey) {
    throw new ObjectStorageException(HINT);
  }

  @Override
  public String signGetUrl(String objectKey, Duration ttl) {
    throw new ObjectStorageException(HINT);
  }

  @Override
  public void putObject(String objectKey, byte[] data, String contentType) {
    throw new ObjectStorageException(HINT);
  }
}
