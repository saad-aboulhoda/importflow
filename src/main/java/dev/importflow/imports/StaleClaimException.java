package dev.importflow.imports;
public class StaleClaimException extends RuntimeException {
    public StaleClaimException() { super("Worker claim is expired, superseded, or its checkpoint has changed"); }
}
