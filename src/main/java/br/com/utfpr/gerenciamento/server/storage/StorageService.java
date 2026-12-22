package br.com.utfpr.gerenciamento.server.storage;

import java.io.InputStream;

/**
 * Armazenamento das imagens dos itens. O bucket é privado: o navegador nunca acessa o
 * armazenamento direto, a API lê o objeto e repassa (GET /item/image?name=...).
 */
public interface StorageService {

    void put(String objectName, InputStream content, long size, String contentType);

    /** Lança {@link StorageObjectNotFoundException} se o objeto não existir. */
    StoredObject get(String objectName);

    void delete(String objectName);
}
