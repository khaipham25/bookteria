package com.devteria.file.repository;

import com.devteria.file.dto.FileInfo;
import com.devteria.file.entity.FileMgmt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Repository;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;

@Repository
public class FileRepository { // Class xử lý các chức năng liên quan đến file.
    @Value("${app.file.storage-dir}")
    String fileStorageDir;

    @Value("${app.file.download-prefix}")
    String urlPrefix;

    public FileInfo store(MultipartFile file) throws IOException { // Nhận file từ request của Client và xử lý upload, có thể phát sinh lỗi đọc/ghi file.
        Path folder = Paths.get(fileStorageDir); // Xác định thư mục lưu file trên máy tính tại ổ D.
        Files.createDirectories(folder);

        String fileExtension = StringUtils.getFilenameExtension(file.getOriginalFilename()); // Lấy phần mở rộng của file gốc, ví dụ avatar.png → png.
        String fileName = Objects.isNull(fileExtension) ? UUID.randomUUID().toString() : UUID.randomUUID().toString() + "." + fileExtension; // Tạo tên file ngẫu nhiên bằng UUID, giữ đuôi file nếu có để tránh trùng tên.
        // UUID ở đây chỉ dùng để đặt tên file, không phải ID của User và cũng không phải ID của file trong Database.
        // Người dùng upload avatar.png, Backend đổi thành 550e8400-....png để tránh trùng tên, nhưng nội dung ảnh vẫn giữ nguyên.

        Path filePath = folder.resolve(fileName).normalize().toAbsolutePath(); // Ghép thư mục với tên file, chuẩn hóa đường dẫn và chuyển thành đường dẫn tuyệt đối.

        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING); // Đọc dữ liệu file Client gửi lên và lưu vào đường dẫn filePath, ghi đè nếu file đã tồn tại.

        return FileInfo.builder()
                .name(fileName)
                .size(file.getSize())
                .contentType(file.getContentType())
                .md5Checksum(DigestUtils.md5DigestAsHex(file.getInputStream()))
                .path(filePath.toString())
                .url(urlPrefix + fileName)
                .build();
    }

    public Resource read(FileMgmt fileMgmt) throws IOException {
        var data = Files.readAllBytes(Paths.get(fileMgmt.getPath()));
        return new ByteArrayResource(data);
    }
}
