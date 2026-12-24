package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import org.hadiroyan.retailhub.exception.BadRequestException;
import org.jboss.resteasy.reactive.multipart.FileUpload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;

class FileStorageServiceTest {

    static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    FileStorageService fileStorageService;
    Uploader uploader;

    UUID storeId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        uploader = mock(Uploader.class);
        Cloudinary cloudinary = spy(new Cloudinary(Map.of("cloud_name", "test-cloud")));
        doReturn(uploader).when(cloudinary).uploader();

        fileStorageService = new FileStorageService();
        fileStorageService.cloudinary = cloudinary;
        fileStorageService.folderPrefix = "products";
    }

    // uploadProductImage()
    @ParameterizedTest
    @CsvSource({ "image/jpeg, 1024", "image/png, 1024", "image/webp, 5242880" })
    void should_upload_valid_image_to_store_folder(String contentType, long size) throws IOException {
        when(uploader.upload(any(File.class), anyMap())).thenReturn(Map.of("public_id", "products/image-1"));

        String publicId = fileStorageService.uploadProductImage(storeId, file(contentType, size));

        assertEquals("products/image-1", publicId);
        verify(uploader).upload(any(File.class),
                argThat((Map<?, ?> options) -> ("products/" + storeId).equals(options.get("folder"))));
    }

    @ParameterizedTest
    @CsvSource({ "image/png, 0", "application/pdf, 1024", "image/svg+xml, 1024", ", 1024", "image/png, 5242881" })
    void should_reject_invalid_file_without_uploading(String contentType, long size) {
        assertThrows(BadRequestException.class,
                () -> fileStorageService.uploadProductImage(storeId, file(contentType, size)));

        verifyNoInteractions(uploader);
    }

    @Test
    void should_fail_when_cloudinary_upload_fails() throws IOException {
        when(uploader.upload(any(File.class), anyMap())).thenThrow(new IOException("timeout"));

        assertThrows(RuntimeException.class,
                () -> fileStorageService.uploadProductImage(storeId, file("image/png", MAX_FILE_SIZE)));
    }

    // deleteFile()
    @Test
    void should_delete_file_from_cloudinary() throws IOException {
        when(uploader.destroy(eq("products/image-1"), anyMap())).thenReturn(Map.of("result", "ok"));

        fileStorageService.deleteFile("products/image-1");

        verify(uploader).destroy(eq("products/image-1"), anyMap());
    }

    @Test
    void should_skip_delete_when_public_id_is_empty() {
        fileStorageService.deleteFile(null);
        fileStorageService.deleteFile(" ");

        verifyNoInteractions(uploader);
    }

    @Test
    void should_not_fail_caller_when_cloudinary_delete_fails() throws IOException {
        when(uploader.destroy(eq("products/image-1"), anyMap())).thenThrow(new IOException("timeout"));

        assertDoesNotThrow(() -> fileStorageService.deleteFile("products/image-1"));
    }

    // buildImageUrl()
    @Test
    void should_build_secure_url_for_public_id() {
        String url = fileStorageService.buildImageUrl("products/image-1");

        assertTrue(url.startsWith("https://"), url);
        assertTrue(url.contains("test-cloud"), url);
        assertTrue(url.contains("/products/image-1"), url);
    }

    @Test
    void should_return_null_url_when_public_id_is_empty() {
        assertNull(fileStorageService.buildImageUrl(null));
        assertNull(fileStorageService.buildImageUrl(" "));
    }

    private FileUpload file(String contentType, long size) {
        FileUpload file = mock(FileUpload.class);
        when(file.fileName()).thenReturn("photo");
        when(file.contentType()).thenReturn(contentType);
        when(file.size()).thenReturn(size);
        when(file.uploadedFile()).thenReturn(Path.of("photo"));
        return file;
    }
}
