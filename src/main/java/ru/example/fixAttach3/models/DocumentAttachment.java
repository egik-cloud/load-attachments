package ru.example.fixAttach3.models;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import javax.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name= "document_attachment")
public class DocumentAttachment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long documentId;
    private String eisId;
    private String documentClass;
    private String filePath;
    private String fileName;
    private String documentClassClsId;
    private String fileHash;
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    private DocumentAttachmentStatus attachmentExecuteState;
    private String fileEisPath;

    // Геттеры и сеттеры

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public void setDocumentId(Long documentId) {
        this.documentId = documentId;
    }

    public String getEisId() {
        return eisId;
    }

    public void setEisId(String eisId) {
        this.eisId = eisId;
    }

    public String getDocumentClass() {
        return documentClass;
    }

    public void setDocumentClass(String documentClass) {
        this.documentClass = documentClass;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getDocumentClassClsId() {
        return documentClassClsId;
    }

    public void setDocumentClassClsId(String documentClassClsId) {
        this.documentClassClsId = documentClassClsId;
    }

    public String getFileHash() {
        return fileHash;
    }

    public void setFileHash(String fileHash) {
        this.fileHash = fileHash;
    }

    public DocumentAttachmentStatus getAttachmentExecuteState() {
        return attachmentExecuteState;
    }

    public void setAttachmentExecuteState(DocumentAttachmentStatus attachmentExecuteState) {
        this.attachmentExecuteState = attachmentExecuteState;
    }

    public String getFileEisPath() {
        return fileEisPath;
    }

    public void setFileEisPath(String fileEisPath) {
        this.fileEisPath = fileEisPath;
    }
}
