package ltm.service;

import ltm.config.AppConfig;
import ltm.config.DatabaseConnector;
import ltm.entities.FileMetadata;
import ltm.repository.FileRepository;
import ltm.utils.FileUtils;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class DistributedFileService implements IDistributedFileService{

    private final DatabaseConnector metadataDb;
    private final List<DatabaseConnector> storageNodes;
    private final FileRepository fileRepository;
    private final ExecutorService executorService;

    // Giới hạn RAM: Chỉ cho phép tối đa 20 chunks chờ trong hàng đợi
    private static final int MAX_CONCURRENT_CHUNKS = 20;

    public DistributedFileService(DatabaseConnector metadataDb,
                                  List<DatabaseConnector> storageNodes,
                                  FileRepository fileRepository) {
        this.metadataDb = metadataDb;
        this.storageNodes = storageNodes;
        this.fileRepository = fileRepository;
        // Tạo ThreadPool dựa trên số lượng poolSize
        this.executorService = Executors.newFixedThreadPool(AppConfig.POOL_SIZE);
        this.fileRepository.initFileMetadataTable(metadataDb);
        for (DatabaseConnector node : this.storageNodes){
            this.fileRepository.initChunkTable(node);
        }
    }

    // ================= UPLOAD LOGIC =================

    @Override
    public String uploadFile(File file, String ownerId) {
        String fileId = UUID.randomUUID().toString();
        DistributedFileService.log.info("Starting upload: {}", file.getName());

        try (Connection metaConn = this.metadataDb.getConnection()) {
            metaConn.setAutoCommit(false); // Begin Transaction cho Metadata

            try {
                // 1. Prepare Metadata
                FileMetadata meta = FileMetadata.builder()
                        .id(fileId)
                        .ownerId(ownerId)
                        .filename(file.getName())
                        .totalSize(file.length())
                        .totalChunks(FileUtils.calculateTotalChunks(file.length()))
                        .build();

                // 2. Save Meta (Pending)
                this.fileRepository.saveMetadata(metaConn, meta);

                // 3. Upload Chunks Parallel
                this.processUploadParallel(fileId, file);

                // 4. Commit Metadata
                metaConn.commit();
                DistributedFileService.log.info("Upload success: {}", fileId);
                return fileId;
            } catch (Exception e) {
                metaConn.rollback(); // Rollback Metadata
                DistributedFileService.log.error("Upload failed, cleaning up distributed chunks...", e);
                this.cleanupOrphanedChunks(fileId); // Rollback Storage Nodes
                throw new RuntimeException("Upload failed", e);
            }
        } catch (SQLException e) {
            throw new RuntimeException("DB Connection Error", e);
        }
    }

    // HÀM BÁC CẦN ĐÂY: VIẾT ĐẦY ĐỦ LOGIC
    private void processUploadParallel(String fileId, File file) throws Exception {
        List<Future<Void>> futures = new ArrayList<>();
        Semaphore limiter = new Semaphore(DistributedFileService.MAX_CONCURRENT_CHUNKS);
        AtomicBoolean hasError = new AtomicBoolean(false);

        try (FileInputStream fis = new FileInputStream(file);
             BufferedInputStream bis = new BufferedInputStream(fis)) {

            byte[] buffer = new byte[FileUtils.CHUNK_SIZE];
            int bytesRead;
            int chunkIndex = 0;

            while ((bytesRead = bis.read(buffer)) != -1) {
                if (hasError.get()) break; // Fail-fast

                limiter.acquire(); // Backpressure control

                // Deep copy data for thread safety
                byte[] data = new byte[bytesRead];
                System.arraycopy(buffer, 0, data, 0, bytesRead);
                final int idx = chunkIndex;

                futures.add(this.executorService.submit(() -> {
                    try {
                        if (hasError.get()) return null;

                        DatabaseConnector node = this.getStorageNode(idx);
                        // Gọi Repository để lưu
                        this.fileRepository.saveChunk(node, fileId, idx, data);

                        return null;
                    } catch (Exception e) {
                        hasError.set(true);
                        throw e;
                    } finally {
                        limiter.release();
                    }
                }));
                chunkIndex++;
            }
        }
        this.waitForFutures(futures, hasError);
    }

    // ================= DOWNLOAD LOGIC =================
    @Override
    public File downloadFile(String fileId, String outputDir) {
        FileMetadata meta = this.fileRepository.getMetadata(this.metadataDb, fileId);
        if (meta == null) throw new RuntimeException("File not found");

        File outFile = new File(outputDir, meta.getFilename());

        File parentDir = outFile.getParentFile();

        // Kiểm tra và tạo thư mục nếu chưa tồn tại
        if (parentDir != null && !parentDir.exists()) {
            boolean created = parentDir.mkdirs();
            if (!created) {
                DistributedFileService.log.warn("Cannot create directory: " + parentDir.getAbsolutePath());
            }
        }

        try (RandomAccessFile raf = new RandomAccessFile(outFile, "rw")) {
            raf.setLength(meta.getTotalSize()); // Pre-allocate space

            this.processDownloadParallel(fileId, meta.getTotalChunks(), raf);

            DistributedFileService.log.info("Download completed: {}", outFile.getAbsolutePath());
            return outFile;
        } catch (Exception e) {
            DistributedFileService.log.error("Download failed", e);
            if (outFile.exists()) outFile.delete(); // Cleanup partial file
            throw new RuntimeException("Download failed", e);
        }
    }

    // HÀM DOWNLOAD ĐẦY ĐỦ LOGIC
    private void processDownloadParallel(String fileId, int totalChunks, RandomAccessFile raf) throws Exception {
        List<Future<Void>> futures = new ArrayList<>();
        Semaphore limiter = new Semaphore(DistributedFileService.MAX_CONCURRENT_CHUNKS);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int i = 0; i < totalChunks; i++) {
            if (hasError.get()) break;
            limiter.acquire();
            final int idx = i;

            futures.add(this.executorService.submit(() -> {
                try {
                    if (hasError.get()) return null;

                    DatabaseConnector node = this.getStorageNode(idx);
                    // Gọi Repository để lấy data
                    byte[] data = this.fileRepository.getChunk(node, fileId, idx);

                    if (data == null) throw new RuntimeException("Missing chunk " + idx);

                    // Critical section: Write to file
                    synchronized (raf) {
                        raf.seek(FileUtils.calculateOffset(idx));
                        raf.write(data);
                    }
                    return null;
                } catch (Exception e) {
                    hasError.set(true);
                    throw e;
                } finally {
                    limiter.release();
                }
            }));
        }
        this.waitForFutures(futures, hasError);
    }

    // ================= HELPERS =================

    private DatabaseConnector getStorageNode(int chunkIndex) {
        return this.storageNodes.get(chunkIndex % this.storageNodes.size());
    }

    private void cleanupOrphanedChunks(String fileId) {
        for (DatabaseConnector node : this.storageNodes) {
            this.fileRepository.deleteChunks(node, fileId);
        }
    }

    private void waitForFutures(List<Future<Void>> futures, AtomicBoolean hasError) throws Exception {
        for (Future<Void> f : futures) {
            if (hasError.get() && !f.isDone()) {
                f.cancel(true);
            } else {
                try {
                    f.get();
                } catch (ExecutionException e) {
                    if (!hasError.get()) throw e;
                } catch (CancellationException e) {
                    // Ignore
                }
            }
        }
        if (hasError.get()) throw new RuntimeException("Async operation failed inside threads");
    }

    @Override
    public void shutdown() {
        this.executorService.shutdown();
    }

    @Override
    public List<FileMetadata> getFilesDistributed(String ownerId) {
        return this.fileRepository.getMetadatas(this.metadataDb,ownerId);
    }

    @Override
    public void deleteFile(String fileId, String ownerId) {
        boolean isMetaDeleted = this.fileRepository.deleteMetadata(this.metadataDb, fileId, ownerId);

        if (!isMetaDeleted) {
            DistributedFileService.log.warn("File metadata not found or already deleted: {}", fileId);
            // Vẫn tiếp tục chạy xuống dưới để dọn dẹp chunks rác (nếu có)
        }

        // Xóa Chunks trên tất cả các Storage Nodes
        // Vì chunks được rải rác (sharding), cách an toàn nhất là gửi lệnh xóa id này đến tất cả nodes.
        for (DatabaseConnector node : this.storageNodes) {
            // Chạy trong try-catch để nếu 1 node chết thì vẫn xóa tiếp các node khác
            try {
                this.fileRepository.deleteChunks(node, fileId);
            } catch (Exception e) {
                DistributedFileService.log.error("Failed to delete chunks on node: " + node, e);
            }
        }
    }
}