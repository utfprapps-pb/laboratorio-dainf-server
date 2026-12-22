package br.com.utfpr.gerenciamento.server.storage.rustfs;

import br.com.utfpr.gerenciamento.server.storage.StorageProperties;
import io.minio.MinioClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cliente S3 do RustFS. A biblioteca io.minio é usada só como cliente S3 genérico:
 * o RustFS implementa a mesma API.
 */
@Configuration
public class RustFSConfig {

    @Bean
    public MinioClient rustfsClient(StorageProperties properties) {
        return MinioClient.builder()
                .endpoint(properties.getUrl())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }
}
