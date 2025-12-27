package ltm.repository;

import ltm.config.DatabaseConnector;
import ltm.entities.FileMetadata;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FileRepository {

    // --- METADATA OPERATIONS ---

    public void initFileMetadataTable(DatabaseConnector dataSource) {
        // SQL tạo bảng metadata + Index cho owner_id để tìm kiếm nhanh
        String sql = """
                    CREATE TABLE IF NOT EXISTS file_metadata (
                        id VARCHAR(36) PRIMARY KEY,
                        owner_id VARCHAR(255) NOT NULL,
                        filename VARCHAR(255) NOT NULL,
                        total_size BIGINT,
                        total_chunks INT,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    );
                    CREATE INDEX IF NOT EXISTS idx_meta_owner ON file_metadata(owner_id);
                """;

        try (var conn = dataSource.getConnection();
             var ps = conn.createStatement()) {
            ps.executeUpdate(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to init metadata table", e);
        }
    }

    public void initChunkTable(DatabaseConnector node) {
        // SQL tạo bảng chunks + Unique Index để đảm bảo 1 file không bị trùng index
        String sql = """
                    CREATE TABLE IF NOT EXISTS file_chunks (
                        id SERIAL PRIMARY KEY,
                        file_id VARCHAR(36) NOT NULL,
                        chunk_index INT NOT NULL,
                        data BYTEA,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    );
                    CREATE INDEX IF NOT EXISTS idx_chunk_file ON file_chunks(file_id);
                    CREATE UNIQUE INDEX IF NOT EXISTS idx_chunk_unique ON file_chunks(file_id, chunk_index);
                """;

        try (var conn = node.getConnection();
             var ps = conn.createStatement()) {
            ps.executeUpdate(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to init chunk table on node: " + node, e);
        }
    }

    public void saveMetadata(Connection conn, FileMetadata meta) throws SQLException {
        String sql = "INSERT INTO file_metadata (id, owner_id, filename, total_size, total_chunks) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meta.getId());
            ps.setString(2, meta.getOwnerId());
            ps.setString(3, meta.getFilename());
            ps.setLong(4, meta.getTotalSize());
            ps.setInt(5, meta.getTotalChunks());
            ps.executeUpdate();
        }
    }

    public FileMetadata getMetadata(DatabaseConnector db, String fileId) {
        String sql = "SELECT * FROM file_metadata WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fileId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return FileMetadata.builder()
                            .id(rs.getString("id"))
                            .ownerId(rs.getString("owner_id"))
                            .filename(rs.getString("filename"))
                            .totalSize(rs.getLong("total_size"))
                            .totalChunks(rs.getInt("total_chunks"))
                            .build();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error fetching metadata", e);
        }
        return null;
    }

    // --- CHUNK OPERATIONS (Dynamic Node) ---

    public void saveChunk(DatabaseConnector node, String fileId, int index, byte[] data) throws SQLException {
        String sql = "INSERT INTO file_chunks (file_id, chunk_index, data) VALUES (?, ?, ?)";
        try (Connection conn = node.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fileId);
            ps.setInt(2, index);
            ps.setBytes(3, data);
            ps.executeUpdate();
        }
    }

    public byte[] getChunk(DatabaseConnector node, String fileId, int index) throws SQLException {
        String sql = "SELECT data FROM file_chunks WHERE file_id = ? AND chunk_index = ?";
        try (Connection conn = node.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fileId);
            ps.setInt(2, index);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBytes("data");
                }
            }
        }
        return null;
    }

    public void deleteChunks(DatabaseConnector node, String fileId) {
        String sql = "DELETE FROM file_chunks WHERE file_id = ?";
        try (Connection conn = node.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fileId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to clean node: " + e.getMessage());
        }
    }

    public List<FileMetadata> getMetadatas(DatabaseConnector dataSource, String ownerId) {
        List<FileMetadata> list = new ArrayList<>();
        String sql = "SELECT * FROM file_metadata WHERE owner_id = ?";

        try (
                var conn = dataSource.getConnection();
                var pstmt = conn.prepareStatement(sql)
        ) {
            pstmt.setString(1, ownerId);

            var rs = pstmt.executeQuery();
            while (rs.next()) {
                FileMetadata fileMetadata = FileMetadata.builder()
                        .id(rs.getString("id"))
                        .ownerId(rs.getString("owner_id"))
                        .filename(rs.getString("filename"))
                        .totalSize(rs.getLong("total_size"))
                        .totalChunks(rs.getInt("total_chunks"))
                        .createdAt(rs.getTimestamp("created_at").toLocalDateTime())
                        .build();
                list.add(fileMetadata);
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("Error when get metadata", e);
        }
    }

    public boolean deleteMetadata(DatabaseConnector db, String fileId, String ownerId) {
        String sql = "DELETE FROM file_metadata WHERE id = ? AND owner_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, fileId);
            stmt.setString(2, ownerId);
            int rows = stmt.executeUpdate();
            return rows > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Error when delete metadata of file ,id :" + fileId, e);
        }
    }
}