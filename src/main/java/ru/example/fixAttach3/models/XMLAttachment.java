package ru.example.fixAttach3.models;
/*
 Вложение в xml
 */
public class XMLAttachment {

    private String fileUrl;
    private String fileName;
    private String fileFingerPrint;
    private String publishedContentId;

    public XMLAttachment(String fileUrl, String fileName, String fileFingerPrint, String publishedContentId){
        this.fileUrl = fileUrl;
        this.fileFingerPrint = fileFingerPrint;
        this.fileName = fileName;
        this.publishedContentId = publishedContentId;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileFingerPrint() {
        return fileFingerPrint;
    }

    public void setFileFingerPrint(String fileFingerPrint) {
        this.fileFingerPrint = fileFingerPrint;
    }

    public String getPublishedContentId() {
        return publishedContentId;
    }

    public void setPublishedContentId(String publishedContentId) {
        this.publishedContentId = publishedContentId;
    }
}
