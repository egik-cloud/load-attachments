package ru.example.fixAttach3.models;

public enum AttachmentFileStatus {
    NOT_PROCESSED("Документ не обработан"),
    PROCESSED("Документ обработан"),
    NOT_FOUND("Документ не найден"),

    WITHOUT_ATTACHMENTS("Документ без вложений"),

    IN_PROCESS("Документ в обработке");

    private final String value;

    AttachmentFileStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

}
