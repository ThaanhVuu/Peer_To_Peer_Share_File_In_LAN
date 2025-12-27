package ltm.service;

import ltm.entities.FileMetadata;
import ltm.entities.User;

import java.io.File;
import java.util.List;
import java.util.UUID;

public interface IDistributedFileService {

    /**
     * Upload một file lên hệ thống phân tán.
     * @param file File nguồn cần upload.
     * @param ownerId ID người sở hữu file.
     * @return fileId (UUID) của file sau khi lưu.
     */
    String uploadFile(File file, String ownerId);

    /**
     * Tải file từ hệ thống phân tán và ghép lại.
     * @param fileId ID của file cần tải.
     * @param outputDir Đường dẫn thư mục chứa file tải về.
     * @return File object trỏ tới file đã tải xong trên ổ cứng.
     */
    File downloadFile(String fileId, String outputDir);

    /**
     * Dọn dẹp tài nguyên (ThreadPool) khi tắt ứng dụng.
     */
    void shutdown();

    List<FileMetadata> getFilesDistributed(String ownerId);

    void deleteFile(String fileId, String ownerId);
}