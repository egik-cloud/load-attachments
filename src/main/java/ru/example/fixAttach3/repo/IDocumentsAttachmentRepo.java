package ru.example.fixAttach3.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.example.fixAttach3.models.AttachmentFileStatus;
import ru.example.fixAttach3.models.DocumentAttachment;
import ru.example.fixAttach3.models.DocumentAttachmentStatus;

import java.util.List;

public interface IDocumentsAttachmentRepo extends JpaRepository<DocumentAttachment, Long> {
    public List<DocumentAttachment> findDocumentAttachmentByDocumentId(Long value);

    public List<DocumentAttachment> findDocumentAttachmentByEisId(String value);

    public Page<DocumentAttachment> findDocumentAttachmentByFileEisPathIsNotNullAndAttachmentExecuteStateIsNullOrAttachmentExecuteStateEquals(DocumentAttachmentStatus value, Pageable pageable);
}
