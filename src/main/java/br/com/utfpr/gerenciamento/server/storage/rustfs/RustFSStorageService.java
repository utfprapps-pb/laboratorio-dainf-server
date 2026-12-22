package br.com.utfpr.gerenciamento.server.storage.rustfs;

import br.com.utfpr.gerenciamento.server.storage.StorageException;
import br.com.utfpr.gerenciamento.server.storage.StorageObjectNotFoundException;
import br.com.utfpr.gerenciamento.server.storage.StorageProperties;
import br.com.utfpr.gerenciamento.server.storage.StorageService;
import br.com.utfpr.gerenciamento.server.storage.StoredObject;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.Set;

@Slf4j
@Service
public class RustFSStorageService implements StorageService {

    private static final Set<String> NOT_FOUND_CODES = Set.of("NoSuchKey", "NoSuchObject", "NotFound");

    private final MinioClient rustfsClient;
    private final StorageProperties properties;

    public RustFSStorageService(MinioClient rustfsClient, StorageProperties properties) {
        this.rustfsClient = rustfsClient;
        this.properties = properties;
    }

    /** O bucket é criado no console do RustFS; a API só avisa se ele não existir. */
    @PostConstruct
    void checkBucket() {
        try {
            boolean exists = rustfsClient.bucketExists(
                    BucketExistsArgs.builder().bucket(properties.getBucket()).build());
            if (!exists) {
                log.error("Bucket '{}' não existe no armazenamento.", properties.getBucket());
            }
        } catch (Exception e) {
            log.error("Não foi possível verificar o bucket '{}': {}", properties.getBucket(), e.getMessage());
        }
    }

    @Override
    public void put(String objectName, InputStream content, long size, String contentType) {
        try {
            rustfsClient.putObject(PutObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .stream(content, size, size >= 0 ? -1 : 10L * 1024 * 1024)
                    .contentType(contentType)
                    .build());
        } catch (Exception e) {
            throw new StorageException("Falha ao gravar " + objectName, e);
        }
    }

    @Override
    public StoredObject get(String objectName) {
        try {
            GetObjectResponse response = rustfsClient.getObject(GetObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .build());
            String length = response.headers().get("Content-Length");
            return new StoredObject(response, response.headers().get("Content-Type"),
                    length != null ? Long.parseLong(length) : -1L);
        } catch (ErrorResponseException e) {
            if (NOT_FOUND_CODES.contains(e.errorResponse().code())) {
                throw new StorageObjectNotFoundException(objectName);
            }
            throw new StorageException("Falha ao ler " + objectName, e);
        } catch (Exception e) {
            throw new StorageException("Falha ao ler " + objectName, e);
        }
    }

    @Override
    public void delete(String objectName) {
        try {
            rustfsClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .build());
        } catch (Exception e) {
            throw new StorageException("Falha ao remover " + objectName, e);
        }
    }
}
