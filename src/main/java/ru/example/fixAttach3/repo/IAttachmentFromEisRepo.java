package ru.example.fixAttach3.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.example.fixAttach3.models.AttachmentFileStatus;
import ru.example.fixAttach3.models.AttachmentFromEis;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public interface IAttachmentFromEisRepo extends JpaRepository<AttachmentFromEis, Long> {

    //public List<AttachmentFromEis> findAttachmentFromEisByDocumentExecuteStatusEquals(AttachmentFileStatus value);

    //public List<AttachmentFromEis> findAttachmentFromEisByDocumentExecuteStatusEquals(AttachmentFileStatus value, Pageable pageable);

    public Page<AttachmentFromEis> findAttachmentFromEisByDocumentExecuteStatusEquals(AttachmentFileStatus value, Pageable pageable);

    @Query("SELECT DISTINCT a.filePath FROM AttachmentFromEis a")
    Set<String> findAllFilePathsRaw();

    default HashSet<String> findAllFilePaths() {
        return new HashSet<>(findAllFilePathsRaw());
    }
}

