package com.travel.controller;

import com.travel.common.BizException;
import com.travel.common.RequireRole;
import com.travel.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 图片上传（后台录景点用）。
 * 只允许管理员上传，只收 png/jpg，大小限制在 2MB 以内，文件名用随机 UUID，防止路径穿越。
 */
@RestController
@RequestMapping("/api/upload")
@RequireRole("ADMIN")
public class FileController {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @PostMapping("/image")
    public Result<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择图片文件");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".png") && !name.endsWith(".jpg") && !name.endsWith(".jpeg")) {
            throw new BizException("只支持 png / jpg 图片");
        }
        if (file.getSize() > 2 * 1024 * 1024) {
            throw new BizException("图片不能超过 2MB");
        }
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String suffix = name.substring(name.lastIndexOf('.'));
            String fileName = UUID.randomUUID().toString().replace("-", "") + suffix;
            Path target = dir.resolve(fileName).normalize();
            // 再确认一次目标路径确实在 uploads 目录里（防 ../../ 之类的路径穿越）
            if (!target.startsWith(dir)) {
                throw new BizException("非法的文件名");
            }
            file.transferTo(target.toFile());
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("url", "/uploads/" + fileName);
            return Result.ok(data);
        } catch (IOException e) {
            throw new BizException("保存图片失败：" + e.getMessage());
        }
    }
}
