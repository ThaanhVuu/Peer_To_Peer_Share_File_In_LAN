package ltm.utils;

import java.io.File;

public class FileUtils {
    public static final int CHUNK_SIZE = 1024 * 1024; // 1MB

    public static int calculateTotalChunks(long fileSize) {
        return (int) Math.ceil((double) fileSize / FileUtils.CHUNK_SIZE);
    }

    public static long calculateOffset(int chunkIndex) {
        return (long) chunkIndex * FileUtils.CHUNK_SIZE;
    }
}