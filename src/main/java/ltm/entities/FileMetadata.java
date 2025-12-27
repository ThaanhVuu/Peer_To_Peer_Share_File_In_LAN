package ltm.entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileMetadata {
    private String id;
    private String ownerId;
    private String filename;
    private long totalSize;
    private int totalChunks;
    private LocalDateTime createdAt;
}