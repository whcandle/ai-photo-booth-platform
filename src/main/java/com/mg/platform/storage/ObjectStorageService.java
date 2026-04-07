package com.mg.platform.storage;

import java.time.Duration;

/**
 * 对象存储抽象：模板包等按 object key 读取与生成 GET 签名 URL。
 */
public interface ObjectStorageService {

  /**
   * 按 key 经存储 SDK 读取对象全部字节（即 OSS 等场景的 downloadFromOSS）。
   *
   * @param objectKey OSS 对象键，如 {@code templates/tpl_001/1.0.0/package.zip}
   * @return 对象内容
   * @throws ObjectStorageException 对象不存在或读失败
   */
  byte[] getObject(String objectKey);

  /**
   * 生成带过期时间的 GET 预签名 URL。
   *
   * @param objectKey OSS 对象键
   * @param ttl       有效期
   * @return 可 HTTP GET 的 URL
   */
  String signGetUrl(String objectKey, Duration ttl);

  /**
   * 上传或覆盖对象。
   *
   * @param objectKey   OSS 对象键
   * @param data        完整内容
   * @param contentType 可空，由实现决定是否设置（如 {@code application/zip}）
   */
  void putObject(String objectKey, byte[] data, String contentType);
}
