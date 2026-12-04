package com.example.ragsearch.exception;

/** Файл превышает допустимый размер загрузки. */
public class DocumentTooLargeException extends RuntimeException {

    public DocumentTooLargeException(String message) {
        super(message);
    }
}
