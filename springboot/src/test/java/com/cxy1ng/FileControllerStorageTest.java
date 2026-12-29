package com.cxy1ng;

import com.cxy1ng.controller.FileController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FileController 存储根目录探测单元测试
 */
class FileControllerStorageTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("从 springboot 子目录启动时自动回溯至项目根目录 files 文件夹")
    void resolvesParentFilesDirWhenStartedFromSpringbootSubdir() throws Exception {
        Path rootFiles = Files.createDirectory(tempDir.resolve("files"));
        Path springbootDir = Files.createDirectory(tempDir.resolve("springboot"));

        Path resolved = FileController.resolveStorageDir("", springbootDir);
        assertEquals(rootFiles.toAbsolutePath().normalize(), resolved);
    }

    @Test
    @DisplayName("优先使用显式配置的 file.upload-dir 或当前工作目录下的 files 文件夹")
    void prefersExplicitDirOrLocalFilesDir() throws Exception {
        Path localFiles = Files.createDirectory(tempDir.resolve("files"));
        assertEquals(localFiles.toAbsolutePath().normalize(), FileController.resolveStorageDir(null, tempDir));

        Path customDir = tempDir.resolve("custom-uploads");
        assertEquals(customDir.toAbsolutePath().normalize(), FileController.resolveStorageDir(customDir.toString(), tempDir));
    }

    @Test
    @DisplayName("deleteStoredFileByUrl 正确清理子目录对应根目录 files 文件并拦截路径穿越")
    void deletesStoredFileSafelyAndBlocksTraversal() throws Exception {
        Path rootFiles = Files.createDirectory(tempDir.resolve("files"));
        Path springbootDir = Files.createDirectory(tempDir.resolve("springboot"));
        Path target = Files.writeString(rootFiles.resolve("avatar-demo.png"), "img");
        Path outside = Files.writeString(tempDir.resolve("secret.txt"), "keep");

        FileController.deleteStoredFileByUrl("http://localhost:8080/files/../secret.txt", springbootDir);
        assertTrue(Files.exists(outside));

        FileController.deleteStoredFileByUrl("http://localhost:8080/files/avatar-demo.png", springbootDir);
        assertFalse(Files.exists(target));
    }
}
