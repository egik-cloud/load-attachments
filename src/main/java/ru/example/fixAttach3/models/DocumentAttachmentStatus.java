package ru.example.fixAttach3.models;

public enum DocumentAttachmentStatus {
    SET_ATTACHMENT_URL("Установлен URL вложения"),
    EMPTY_ATTACHMENT_URL("URL вложения не установлен"),
    DOWNLOADING_ATTACHMENT("Вложение скачивается"),
    ATTACHMENT_DOWNLOADED("Вложение скачено");

    private final String value;

    DocumentAttachmentStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }


}
