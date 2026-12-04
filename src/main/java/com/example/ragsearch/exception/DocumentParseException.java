package com.example.ragsearch.exception;

/** Документ не удалось прочитать или в нём нет извлекаемого текста. */
public class DocumentParseException extends RuntimeException {

    public DocumentParseException(String message) {
        super(message);
    }

    public DocumentParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
