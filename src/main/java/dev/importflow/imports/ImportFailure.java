package dev.importflow.imports;
public class ImportFailure extends RuntimeException {
    public ImportFailure(String message) { super(message); }
    public ImportFailure(String message, Throwable cause) { super(message, cause); }
}
