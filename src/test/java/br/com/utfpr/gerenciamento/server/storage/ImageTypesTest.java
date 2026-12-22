package br.com.utfpr.gerenciamento.server.storage;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTypesTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D,
            'I', 'H', 'D', 'R', 0, 0, 0, 1, 0, 0, 0, 1, 8, 6, 0, 0, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10,
            'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};

    @Test
    void detectsImagesByContent() throws Exception {
        assertThat(ImageTypes.detect(new ByteArrayInputStream(PNG))).isEqualTo("image/png");
        assertThat(ImageTypes.detect(new ByteArrayInputStream(JPEG))).isEqualTo("image/jpeg");
    }

    @Test
    void rejectsNonImages() throws Exception {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script/></svg>".getBytes(StandardCharsets.UTF_8);
        byte[] pdf = "%PDF-1.4 fake pdf content here....".getBytes(StandardCharsets.UTF_8);
        assertThat(ImageTypes.detect(new ByteArrayInputStream(svg))).isNull();
        assertThat(ImageTypes.detect(new ByteArrayInputStream(pdf))).isNull();
    }

    @Test
    void newNamesAreFlatAndValid() {
        String name = ImageTypes.newObjectName("image/png");
        assertThat(name).matches("[0-9a-f]{32}\\.png");
        assertThat(ImageTypes.isValidObjectName(name)).isTrue();
    }

    @Test
    void rejectsPathsAndTraversal() {
        assertThat(ImageTypes.isValidObjectName("../etc/passwd")).isFalse();
        assertThat(ImageTypes.isValidObjectName("pasta/img.png")).isFalse();
        assertThat(ImageTypes.isValidObjectName("a..png")).isFalse();
        assertThat(ImageTypes.isValidObjectName("")).isFalse();
        assertThat(ImageTypes.isValidObjectName(null)).isFalse();
        assertThat(ImageTypes.isValidObjectName(".hidden")).isFalse();
    }

    @Test
    void unsafeTypesAreServedAsOctetStream() {
        assertThat(ImageTypes.safeResponseType("image/svg+xml")).isEqualTo("application/octet-stream");
        assertThat(ImageTypes.safeResponseType("image/JPG")).isEqualTo("image/jpeg");
        assertThat(ImageTypes.safeResponseType(null)).isEqualTo("application/octet-stream");
    }
}
