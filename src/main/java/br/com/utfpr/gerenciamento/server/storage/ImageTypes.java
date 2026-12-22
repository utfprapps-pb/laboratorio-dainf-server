package br.com.utfpr.gerenciamento.server.storage;

import cn.hutool.core.io.FileTypeUtil;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Tipos de imagem aceitos e nomes dos objetos no bucket. SVG fica de fora (pode conter script). */
public final class ImageTypes {

    private static final Map<String, String> BY_EXTENSION = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "gif", "image/gif",
            "bmp", "image/bmp",
            "webp", "image/webp");

    private static final Set<String> ALLOWED = Set.copyOf(BY_EXTENSION.values());

    /** Nomes gerados pela API: uuid + extensão, sem pastas. */
    private static final Pattern OBJECT_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,254}");

    private ImageTypes() {
    }

    /**
     * Detecta o tipo pelo conteúdo (bytes iniciais), não pelo nome nem pelo Content-Type
     * enviado. Devolve null se não for uma imagem aceita.
     */
    public static String detect(InputStream content) throws IOException {
        String type = FileTypeUtil.getType(content);
        return type == null ? null : BY_EXTENSION.get(type.toLowerCase(Locale.ROOT));
    }

    public static String extension(String contentType) {
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/bmp" -> ".bmp";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    public static String newObjectName(String contentType) {
        return UUID.randomUUID().toString().replace("-", "") + extension(contentType);
    }

    public static boolean isValidObjectName(String name) {
        return name != null && OBJECT_NAME.matcher(name).matches() && !name.contains("..");
    }

    /** Tipo seguro para a resposta: fora da lista vira application/octet-stream. */
    public static String safeResponseType(String contentType) {
        if (contentType == null) {
            return "application/octet-stream";
        }
        int semicolon = contentType.indexOf(';');
        String type = (semicolon >= 0 ? contentType.substring(0, semicolon) : contentType)
                .trim().toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(type)) {
            type = "image/jpeg";
        }
        return ALLOWED.contains(type) ? type : "application/octet-stream";
    }
}
