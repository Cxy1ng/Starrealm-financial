package com.cxy1ng.controller;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.common.Result;
import com.cxy1ng.exception.CustomException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/files")
public class FileController {

    private static final String filePath = System.getProperty("user.dir") + "/files/";
    private static final Set<String> ALLOWED_IMAGE_EXTS = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final long MAX_EDITOR_IMAGE_BYTES = 10L * 1024 * 1024;

    @Value("${server.port:8080}")
    private String port;

    @Value("${ip:localhost}")
    private String ip;

    @PostMapping("/upload")
    public Result upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new CustomException(400, "上传文件不能为空");
        }
        String fileName = sanitizeFileName(file.getOriginalFilename());
        String ext = extractExt(fileName);
        if (!ALLOWED_IMAGE_EXTS.contains(ext)) {
            throw new CustomException(400, "仅支持上传 JPG、PNG、GIF、WEBP 格式图片");
        }
        String flag;
        synchronized (FileController.class) {
            flag = System.currentTimeMillis() + "";
            ThreadUtil.sleep(1L);
        }
        try {
            if (!FileUtil.isDirectory(filePath)) {
                FileUtil.mkdir(filePath);
            }
            FileUtil.writeBytes(file.getBytes(), filePath + flag + "-" + fileName);
        } catch (Exception e) {
            throw new CustomException(500, "文件保存失败");
        }
        String http = "http://" + ip + ":" + port + "/files/";
        return Result.success(http + flag + "-" + fileName);
    }

    @GetMapping("/{flag}")
    public void avatarPath(@PathVariable String flag, HttpServletResponse response) {
        OutputStream os;
        try {
            if (StrUtil.isNotEmpty(flag) && !flag.contains("..") && !flag.contains("/") && !flag.contains("\\")) {
                java.io.File targetFile = new java.io.File(filePath + flag);
                if (!targetFile.isFile()) {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                String contentType = resolveImageContentType(flag);
                if (contentType != null) {
                    response.setContentType(contentType);
                    response.addHeader("Content-Disposition", "inline;filename=" + URLEncoder.encode(flag, StandardCharsets.UTF_8));
                } else {
                    response.addHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(flag, StandardCharsets.UTF_8));
                    response.setContentType("application/octet-stream");
                }
                byte[] bytes = FileUtil.readBytes(targetFile);
                os = response.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            }
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @PostMapping("/editor/upload")
    public Map<String, Object> editorUpload(MultipartFile file) {
        Map<String, Object> resmap = new HashMap<>();
        if (file == null || file.isEmpty()) {
            resmap.put("errno", 1);
            resmap.put("message", "请选择要上传的图片文件");
            return resmap;
        }
        if (file.getSize() > MAX_EDITOR_IMAGE_BYTES) {
            resmap.put("errno", 1);
            resmap.put("message", "正文图片大小不能超过 10MB");
            return resmap;
        }
        String fileName = sanitizeFileName(file.getOriginalFilename());
        String ext = extractExt(fileName);
        if (!ALLOWED_IMAGE_EXTS.contains(ext)) {
            resmap.put("errno", 1);
            resmap.put("message", "正文仅支持上传 JPG/PNG/GIF/WEBP 图片，音视频请插入网易云/B站/YouTube 卡片");
            return resmap;
        }
        String flag;
        synchronized (FileController.class) {
            flag = System.currentTimeMillis() + "";
            ThreadUtil.sleep(1L);
        }
        try {
            if (!FileUtil.isDirectory(filePath)) {
                FileUtil.mkdir(filePath);
            }
            FileUtil.writeBytes(file.getBytes(), filePath + flag + "-" + fileName);
        } catch (Exception e) {
            resmap.put("errno", 1);
            resmap.put("message", "文件上传失败");
            return resmap;
        }
        String url = "http://" + ip + ":" + port + "/files/" + flag + "-" + fileName;
        resmap.put("errno", 0);
        resmap.put("data", CollUtil.newArrayList(Dict.create().set("url", url)));
        return resmap;
    }

    @DeleteMapping("/{flag}")
    public void delFile(@PathVariable String flag) {
        if (StrUtil.isBlank(flag) || flag.contains("..") || flag.contains("/") || flag.contains("\\")) {
            return;
        }
        FileUtil.del(filePath + flag);
    }

    private String sanitizeFileName(String original) {
        String name = StrUtil.blankToDefault(original, "image.png").replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\r\\n\\t\"'<>|?*:]", "_").trim();
        return StrUtil.isBlank(name) ? "image.png" : name;
    }

    private String extractExt(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String resolveImageContentType(String flag) {
        String ext = extractExt(flag);
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> null;
        };
    }

}
