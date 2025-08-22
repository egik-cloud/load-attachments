package ru.example.fixAttach3.models;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import javax.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name= "attachment_from_eis")
public class AttachmentFromEis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private BigDecimal id;

    /*
     Путь к файлу в файловой системе
     */
    String filePath;

    /*
    Статус обработки этого файл. 0 - не обработан, 1 - обработан, 2 - не найден в системе
     */
    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    AttachmentFileStatus documentExecuteStatus;

    public AttachmentFromEis(String filePath){
        this.setFilePath(filePath);
        this.setDocumentExecuteStatus(AttachmentFileStatus.NOT_PROCESSED);
    }

    public AttachmentFromEis(){

    }

    public BigDecimal getId() {
        return id;
    }

    public void setId(BigDecimal id) {
        this.id = id;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public AttachmentFileStatus getDocumentExecuteStatus() {
        return documentExecuteStatus;
    }

    public void setDocumentExecuteStatus(AttachmentFileStatus documentExecuteStatus) {
        this.documentExecuteStatus = documentExecuteStatus;
    }
}
