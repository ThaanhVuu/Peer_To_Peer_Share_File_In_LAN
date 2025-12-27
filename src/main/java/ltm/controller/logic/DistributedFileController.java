package ltm.controller.logic;

import ltm.entities.FileMetadata;
import ltm.entities.User;
import ltm.service.IDistributedFileService;

import java.io.File;
import java.util.List;

public class DistributedFileController {
    private final IDistributedFileService distributedFileService;
    private final User user;

    public DistributedFileController(IDistributedFileService distributedFileService, User user) {
        this.distributedFileService = distributedFileService;
        this.user = user;
    }

    public String uploadFile(File file, String owner){
        return this.distributedFileService.uploadFile(file, owner);
    }

    public File dowloadFile(String fileId, String outputDir){
        return this.distributedFileService.downloadFile(fileId, outputDir);
    }

    public List<FileMetadata> getFilesDistributed(String owner){
        //where owner_id = owner OR receiver_id = receiver
        return this.distributedFileService.getFilesDistributed(owner);
    }

    public void deleteFile(String id, String ownerId){
        this.distributedFileService.deleteFile(id, ownerId);
    }
}
