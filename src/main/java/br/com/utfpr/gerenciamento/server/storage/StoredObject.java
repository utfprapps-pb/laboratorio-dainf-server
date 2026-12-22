package br.com.utfpr.gerenciamento.server.storage;

import java.io.InputStream;

/** Objeto lido do armazenamento. size é -1 quando desconhecido. */
public record StoredObject(InputStream content, String contentType, long size) {
}
