package br.com.utfpr.gerenciamento.server.storage;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Conexão com o armazenamento de objetos compatível com S3 (RustFS).
 * Lê RUSTFS_* e, na falta delas, as antigas MINIO_* (deploys ainda não migrados).
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "storage")
public class StorageProperties {

    /** Endpoint S3 com protocolo e porta, ex.: http://rustfs:9000. */
    private String url;

    /** Bucket das imagens dos itens. */
    private String bucket;

    private String accessKey;

    private String secretKey;
}
