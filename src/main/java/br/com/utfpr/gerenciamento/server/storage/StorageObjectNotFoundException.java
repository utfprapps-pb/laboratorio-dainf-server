package br.com.utfpr.gerenciamento.server.storage;

public class StorageObjectNotFoundException extends StorageException {

    public StorageObjectNotFoundException(String objectName) {
        super("Objeto não encontrado no armazenamento: " + objectName);
    }
}
