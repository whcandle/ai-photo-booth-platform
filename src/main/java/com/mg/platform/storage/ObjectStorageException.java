package com.mg.platform.storage;

/**
 * 对象存储访问失败（不存在、无权限、网络等）。
 */
public class ObjectStorageException extends RuntimeException {

  public ObjectStorageException(String message) {
    super(message);
  }

  public ObjectStorageException(String message, Throwable cause) {
    super(message, cause);
  }
}
